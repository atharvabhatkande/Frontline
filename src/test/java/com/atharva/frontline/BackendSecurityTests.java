package com.atharva.frontline;

import com.atharva.frontline.config.TicketTools;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.Priority;
import com.atharva.frontline.enums.RoleType;
import com.atharva.frontline.enums.TicketAssignmentStatus;
import com.atharva.frontline.enums.TicketStatus;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.repository.CustomerRepository;
import com.atharva.frontline.repository.CustomUsersRepository;
import com.atharva.frontline.repository.InvitationRepository;
import com.atharva.frontline.repository.TicketAssignmentRepository;
import com.atharva.frontline.repository.TicketRepository;
import com.atharva.frontline.security.AccountType;
import com.atharva.frontline.security.OpaqueToken;
import com.atharva.frontline.service.TicketService;
import com.atharva.frontline.util.JwtUtil;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.util.LinkedMultiValueMap;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"frontline.invitation.registration-url=", "spring.servlet.multipart.max-file-size=128KB",
                "spring.servlet.multipart.max-request-size=160KB", "frontline.attachments.max-ticket-files=3",
                "frontline.attachments.max-account-files=4"})
class BackendSecurityTests {
    private static final String BASE = "/frontline/v1";
    private static final String PASSWORD = "test-only-password";
    private static final String FRAME_END = String.valueOf((char) 0);

    @Autowired private TestRestTemplate http;
    @Autowired private CustomUsersRepository users;
    @Autowired private CustomerRepository customers;
    @Autowired private TicketRepository tickets;
    @Autowired private TicketAssignmentRepository assignments;
    @Autowired private InvitationRepository invitations;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwt;
    @Autowired private TicketService ticketService;
    @Autowired private SimpleBrokerMessageHandler broker;
    @Autowired private SimpUserRegistry socketUsers;
    @LocalServerPort private int port;

    @MockitoBean private JavaMailSender mail;
    @MockitoBean private ChatClient chatClient;

    @BeforeEach
    void configureHttpClient() {
        http.getRestTemplate().setRequestFactory(new JdkClientHttpRequestFactory());
    }

    @Test
    void invitationsEnforceRoleAndAccountTypeAndCanBeUsedOnce() {
        Users agent = staff(RoleType.AGENT);
        Users manager = staff(RoleType.MANAGER);
        Users admin = staff(RoleType.SUPER_ADMIN);
        String email = email();
        for (Users inviter : new Users[]{agent, manager, admin}) {
            assertThat(post("/invite", staffToken(inviter), Map.of("email", email, "role", "SUPER_ADMIN"))
                    .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }
        assertThat(post("/invite", staffToken(agent), Map.of("email", email, "role", "AGENT"))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(mail);

        assertThat(post("/invite", staffToken(manager), Map.of("email", email, "role", "AGENT"))
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        var sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(sent.capture());
        String code = sent.getValue().getText().substring("Your invitation code: ".length());
        assertThat(invitations.findAll()).anyMatch(invite ->
                invite.getUsername().equals(email) && invite.getCode().equals(OpaqueToken.digest(code)));

        var registration = Map.of("username", email, "password", PASSWORD, "code", code,
                "firstName", "Test", "lastName", "Customer", "phoneNumber", "1234567890");
        assertThat(post("/auth/customer/register", null, registration).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(post("/auth/user/register", null, registration).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(users.findByUsername(email).orElseThrow().getRole()).isEqualTo(RoleType.AGENT);
        assertThat(post("/auth/user/register", null, registration).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        reset(mail);
        String customerEmail = email();
        assertThat(post("/invite", staffToken(agent), Map.of("email", customerEmail, "role", "CUSTOMER"))
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(mail).send(sent.capture());
        String customerCode = sent.getValue().getText().substring("Your invitation code: ".length());
        var customerRegistration = Map.of("username", customerEmail, "password", PASSWORD, "code", customerCode,
                "firstName", "Test", "lastName", "Customer", "phoneNumber", "1234567890");
        assertThat(post("/auth/user/register", null, customerRegistration).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(post("/auth/customer/register", null, customerRegistration).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void sessionsSeparateAccountTypesRotateRefreshAndRejectDisabledAccounts() {
        String email = email();
        Users staff = users.save(Users.builder().username(email).role(RoleType.AGENT).isEnabled(true)
                .password(passwordEncoder.encode("different-staff-password")).build());
        Customer customer = customer(email);
        Ticket ticket = ticket(customer, TicketStatus.OPEN);
        var login = Map.of("username", email, "password", PASSWORD);
        assertThat(post("/auth/user/login", null, login).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var staffSession = post("/auth/user/login", null, Map.of("username", email, "password", "different-staff-password"));
        assertThat(staffSession.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(field(staffSession, "role")).isEqualTo("AGENT");
        staff.setRole(RoleType.MANAGER);
        users.save(staff);
        var staffRenewed = post("/auth/user/refresh", null, Map.of("refreshToken", field(staffSession, "refreshToken")));
        assertThat(staffRenewed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(field(staffRenewed, "role")).isEqualTo("MANAGER");

        var session = post("/auth/customer/login", null, login);
        assertThat(session.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(field(session, "role")).isEqualTo("CUSTOMER");
        String access = field(session, "accessToken");
        String refresh = field(session, "refreshToken");
        assertThat(get("/ticket?ticketNo=" + ticket.getTicketNo(), access).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(post("/auth/user/refresh", null, Map.of("refreshToken", refresh)).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        var renewed = post("/auth/customer/refresh", "expired-access-token", Map.of("refreshToken", refresh));
        assertThat(renewed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(field(renewed, "role")).isEqualTo("CUSTOMER");
        assertThat(field(renewed, "refreshToken")).isNotEqualTo(refresh);
        assertThat(post("/auth/customer/refresh", null, Map.of("refreshToken", refresh)).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(post("/auth/customer/logout", null, Map.of("refreshToken", field(renewed, "refreshToken")))
                .getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(post("/auth/customer/refresh", null, Map.of("refreshToken", field(renewed, "refreshToken")))
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        var secondSession = post("/auth/customer/login", null, login);

        customer.setEnabled(false);
        customers.save(customer);
        assertThat(get("/ticket?ticketNo=" + ticket.getTicketNo(), access).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(post("/auth/customer/refresh", null, Map.of("refreshToken", field(secondSession, "refreshToken")))
                .getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        staff.setEnabled(false);
        users.save(staff);
        assertThat(get("/assign/agent", staffToken(staff)).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void ticketsChatsAndRatingsEnforceOwnershipAndCurrentAssignment() {
        Customer owner = customer(email());
        Customer outsider = customer(email());
        Users assigned = staff(RoleType.AGENT);
        Users historical = staff(RoleType.AGENT);
        Users manager = staff(RoleType.MANAGER);
        Ticket ticket = ticket(owner, TicketStatus.RESOLVED);
        assignment(ticket, assigned, true);
        assignment(ticket, historical, false);

        String detail = "/ticket?ticketNo=" + ticket.getTicketNo();
        assertThat(get(detail, null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(get(detail, customerToken(owner)).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(get(detail, staffToken(assigned)).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(get(detail, staffToken(manager)).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(get(detail, staffToken(historical)).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get(detail, customerToken(outsider)).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get("/ticket/all", staffToken(manager)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get("/assign/agent", staffToken(historical)).getBody().path("data").path("data").isEmpty()).isTrue();

        var chat = Map.of("ticketNo", ticket.getTicketNo());
        assertThat(post("/chat", staffToken(historical), chat).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(post("/chat", customerToken(outsider), chat).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(post("/chat", staffToken(assigned), chat).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(post("/chat", customerToken(outsider), chat).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        String rating = "/rating?ticketNo=" + ticket.getTicketNo();
        var feedback = Map.of("rating", 5);
        assertThat(post(rating, staffToken(assigned), feedback).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(post(rating, customerToken(outsider), feedback).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(post(rating, customerToken(owner), feedback).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(post(rating, customerToken(owner), feedback).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void assignmentsRequireManagersEnabledAgentsAndOneCurrentAssignee() {
        Customer owner = customer(email());
        Users manager = staff(RoleType.MANAGER);
        Users first = staff(RoleType.AGENT);
        Users second = staff(RoleType.AGENT);
        Ticket ticket = ticket(owner, TicketStatus.OPEN);

        var firstAssignment = Map.of("ticketNo", ticket.getTicketNo(), "agentId", first.getId());
        assertThat(post("/assign", staffToken(first), firstAssignment).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(post("/assign", staffToken(manager), Map.of("ticketNo", ticket.getTicketNo(), "agentId", manager.getId()))
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(post("/assign", staffToken(manager), firstAssignment).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        var secondAssignment = Map.of("ticketNo", ticket.getTicketNo(), "agentId", second.getId());
        assertThat(post("/assign", staffToken(manager), secondAssignment).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(post("/assign/escalate", staffToken(manager), secondAssignment).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String detail = "/ticket?ticketNo=" + ticket.getTicketNo();
        assertThat(get(detail, staffToken(first)).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get(detail, staffToken(second)).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void copilotRejectsUnauthorizedTicketsAndReturnsOnlyScopedHistory() {
        Customer owner = customer(email());
        Customer anotherCustomer = customer(email());
        Users assigned = staff(RoleType.AGENT);
        Users otherAgent = staff(RoleType.AGENT);
        Users manager = staff(RoleType.MANAGER);
        Ticket selected = ticket(owner, TicketStatus.OPEN);
        Ticket sameCustomer = ticket(owner, TicketStatus.OPEN);
        Ticket another = ticket(anotherCustomer, TicketStatus.OPEN);
        assignment(selected, assigned, true);
        assignment(sameCustomer, otherAgent, true);
        assignment(another, assigned, true);

        var request = Map.of("ticketNo", selected.getTicketNo(), "message", "Give me the customer's history");
        assertThat(post("/copilot/chat", customerToken(owner), request).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(post("/copilot/chat", staffToken(otherAgent), request).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verifyNoInteractions(chatClient);

        var prompt = mock(ChatClient.ChatClientRequestSpec.class);
        var call = mock(ChatClient.CallResponseSpec.class);
        when(chatClient.prompt()).thenReturn(prompt);
        when(prompt.system(anyString())).thenReturn(prompt);
        when(prompt.user(anyString())).thenReturn(prompt);
        var bound = ArgumentCaptor.forClass(TicketTools.class);
        when(prompt.tools(bound.capture())).thenReturn(prompt);
        when(prompt.call()).thenReturn(call);
        when(call.content()).thenReturn("Scoped response");
        var result = post("/copilot/chat", staffToken(assigned), request);
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getBody().path("response").asText()).isEqualTo("Scoped response");
        assertThat(bound.getValue().getCustomerHistory()).extracting(TicketTools.TicketHistoryItem::ticketNumber)
                .containsExactly(selected.getTicketNo());
        var callbacks = ToolCallbacks.from(bound.getValue());
        assertThat(callbacks).hasSize(1);
        assertThat(callbacks[0].call("{}"))
                .contains(selected.getTicketNo())
                .doesNotContain(sameCustomer.getTicketNo(), another.getTicketNo(), "Private details");
        assertThat(new TicketTools(ticketService, selected.getTicketNo(), manager).getCustomerHistory())
                .extracting(TicketTools.TicketHistoryItem::ticketNumber)
                .containsExactly(sameCustomer.getTicketNo(), selected.getTicketNo());

        for (TicketAssignment active : assignments.findAllByTicket_IdAndIsCurrentAgentTrue(selected.getId())) {
            active.setCurrentAgent(false);
            assignments.save(active);
        }
        assertThatThrownBy(() -> bound.getValue().getCustomerHistory()).isInstanceOf(NotFoundException.class);
    }

    @Test
    void rejectsCrossOriginWebsocketHandshake() {
        var client = HttpClient.newHttpClient().newWebSocketBuilder().connectTimeout(Duration.ofSeconds(5))
                .header("Origin", "https://untrusted.example");
        assertThatThrownBy(() -> client.buildAsync(URI.create("ws://127.0.0.1:" + port + BASE + "/ws"),
                new WebSocket.Listener() {}).join())
                .hasCauseInstanceOf(WebSocketHandshakeException.class)
                .satisfies(error -> assertThat(((WebSocketHandshakeException) error.getCause()).getResponse().statusCode())
                        .isEqualTo(403));
    }

    @Test
    void stompRequiresBearerRestrictsSubscriptionsAndSendsAndRechecksRoleOnDelivery() throws Exception {
        Users manager = staff(RoleType.MANAGER);
        Users agent = staff(RoleType.AGENT);
        Customer customer = customer(email());

        try (StompPeer anonymous = new StompPeer()) {
            anonymous.send("CONNECT\naccept-version:1.2\nhost:localhost\n\n");
            assertThat(anonymous.receive()).startsWith("ERROR");
        }
        try (StompPeer lowerRole = new StompPeer()) {
            lowerRole.connect(staffToken(agent));
            lowerRole.send("SUBSCRIBE\nid:sub\ndestination:/topic/manager\n\n");
            assertThat(lowerRole.receive()).startsWith("ERROR");
        }
        try (StompPeer sender = new StompPeer()) {
            sender.connect(staffToken(manager));
            sender.send("SEND\ndestination:/topic/manager\n\nuntrusted");
            assertThat(sender.receive()).startsWith("ERROR");
        }
        try (StompPeer subscriber = new StompPeer()) {
            subscriber.connect(staffToken(manager));
            subscriber.send("SUBSCRIBE\nid:sub\ndestination:/topic/manager\n\n");
            var headers = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
            headers.setDestination("/topic/manager");
            var brokerMessage = MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
            await().atMost(Duration.ofSeconds(5)).until(() ->
                    !broker.getSubscriptionRegistry().findSubscriptions(brokerMessage).isEmpty());
            String firstSubject = "authorized-" + UUID.randomUUID();
            assertThat(post("/ticket/open-ticket", customerToken(customer),
                    Map.of("subject", firstSubject, "description", "local test")).getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(subscriber.receive()).startsWith("MESSAGE").contains(firstSubject);

            manager.setRole(RoleType.AGENT);
            users.save(manager);
            assertThat(post("/ticket/open-ticket", customerToken(customer),
                    Map.of("subject", "after-demotion-" + UUID.randomUUID(), "description", "local test")).getStatusCode())
                    .isEqualTo(HttpStatus.CREATED);
            assertThat(subscriber.frames.poll(1, TimeUnit.SECONDS)).isNull();
        }
    }

    @Test
    void staffDirectoriesAndPendingInvitationsRespectTheirScope() {
        Users admin = staff(RoleType.SUPER_ADMIN);
        Users manager = staff(RoleType.MANAGER);
        Users agent = staff(RoleType.AGENT);
        Customer owner = customer(email());
        Ticket owned = ticket(owner, TicketStatus.OPEN);

        assertThat(get("/user/staff", staffToken(manager)).getStatusCode().value()).isEqualTo(403);
        var staffList = get("/user/staff?size=100", staffToken(admin));
        assertThat(staffList.getStatusCode().value()).isEqualTo(200);
        assertThat(staffList.getBody().at("/data/data")).anySatisfy(item -> {
            assertThat(item.path("username").asText()).isEqualTo(manager.getUsername());
            assertThat(item.path("role").asText()).isEqualTo("MANAGER");
            assertThat(item.has("password")).isFalse();
        });

        String detail = "/ticket?ticketNo=" + owned.getTicketNo();
        assertThat(get(detail, staffToken(manager)).getBody().at("/data/requester/email").asText())
                .isEqualTo(owner.getUsername());
        assertThat(get(detail, customerToken(owner)).getBody().at("/data/requester").isNull()).isTrue();
        assertThat(get("/ticket/queue?assigned=true&q=" + owned.getTicketNo(), staffToken(manager))
                .getBody().at("/data/totalElements").asLong()).isZero();

        String invitee = email();
        assertThat(post("/invite", staffToken(manager), Map.of("email", invitee, "role", "AGENT"))
                .getStatusCode().value()).isEqualTo(201);
        var pending = get("/invite", staffToken(manager)).getBody().at("/data/data/0");
        assertThat(pending.path("email").asText()).isEqualTo(invitee);
        assertThat(pending.has("code")).isFalse();
        String revoke = "/invite/" + pending.path("id").asLong();
        assertThat(request(HttpMethod.DELETE, revoke, staffToken(agent), null).getStatusCode().value()).isEqualTo(404);
        assertThat(request(HttpMethod.DELETE, revoke, staffToken(admin), null).getStatusCode().value()).isEqualTo(200);
        assertThat(get("/invite", staffToken(manager)).getBody().at("/data/data").isEmpty()).isTrue();
    }

    private ResponseEntity<JsonNode> get(String path, String token) {
        return request(HttpMethod.GET, path, token, null);
    }

    private ResponseEntity<JsonNode> post(String path, String token, Map<String, ?> body) {
        return request(HttpMethod.POST, path, token, body);
    }

    private ResponseEntity<JsonNode> request(HttpMethod method, String path, String token, Map<String, ?> body) {
        return request(method, path, token, body, null);
    }

    private ResponseEntity<JsonNode> request(HttpMethod method, String path, String token, Map<String, ?> body,
                                             String idempotencyKey) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        if (body != null) {
            headers.setContentType(MediaType.APPLICATION_JSON);
        }
        if (idempotencyKey != null) {
            headers.set("Idempotency-Key", idempotencyKey);
        }
        URI uri = URI.create("http://127.0.0.1:" + port + BASE + path);
        return http.exchange(uri, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    @Test
    void lifecycleProtectsTransitionsAndExposesResolutionHistoryAndFeedback() {
        Customer owner = customer(email());
        Customer outsider = customer(email());
        Users agent = staff(RoleType.AGENT);
        Users manager = staff(RoleType.MANAGER);
        String customer = customerToken(owner);
        String other = customerToken(outsider);
        String worker = staffToken(agent);
        String supervisor = staffToken(manager);
        String ticket = open(customer, "Lifecycle " + UUID.randomUUID());

        assertThat(status(ticket, supervisor, "OPEN", "RESOLVED", "Fixed").getStatusCode().value()).isEqualTo(409);
        assertThat(status(ticket, other, "OPEN", "CLOSED", null).getStatusCode().value()).isEqualTo(404);
        assertThat(post("/rating?ticketNo=" + ticket, customer, Map.of("rating", 4)).getStatusCode().value()).isEqualTo(403);
        assertThat(post("/assign", supervisor, Map.of("ticketNo", ticket, "agentId", agent.getId()))
                .getStatusCode().value()).isEqualTo(201);
        assertThat(get("/assign/agent?status=ASSIGNED", worker).getBody().at("/data/data/0/assignedById").asLong())
                .isEqualTo(manager.getId());
        assertThat(status(ticket, customer, "ASSIGNED", "IN_PROGRESS", null).getStatusCode().value()).isEqualTo(403);
        assertThat(status(ticket, worker, "ASSIGNED", "IN_PROGRESS", null).getStatusCode().value()).isEqualTo(200);
        assertThat(status(ticket, worker, "ASSIGNED", "RESOLVED", "Fixed").getStatusCode().value()).isEqualTo(409);
        var missingComment = status(ticket, worker, "IN_PROGRESS", "RESOLVED", null);
        assertThat(missingComment.getStatusCode().value()).isEqualTo(400);
        assertThat(missingComment.getBody().at("/errors/0/statusCode").asInt()).isEqualTo(400);
        var resolved = status(ticket, worker, "IN_PROGRESS", "RESOLVED", "Fixed a login issue");
        assertThat(resolved.getStatusCode().value()).isEqualTo(200);
        assertThat(resolved.getBody().at("/data/resolvedAt").isTextual()).isTrue();
        assertThat(status(ticket, worker, "IN_PROGRESS", "RESOLVED", "Fixed a login issue").getStatusCode().value())
                .isEqualTo(200);
        assertThat(status(ticket, worker, "RESOLVED", "CLOSED", null).getStatusCode().value()).isEqualTo(403);
        assertThat(status(ticket, customer, "RESOLVED", "CLOSED", null).getBody().at("/data/closedAt").isTextual()).isTrue();

        String rating = "/rating?ticketNo=" + ticket;
        assertThat(post(rating, customer, Map.of("rating", 4, "description", "Good")).getStatusCode().value()).isEqualTo(201);
        assertThat(get(rating, supervisor).getBody().at("/data/rating").asInt()).isEqualTo(4);
        assertThat(get(rating, customer).getStatusCode().value()).isEqualTo(200);
        assertThat(get(rating, other).getStatusCode().value()).isEqualTo(404);
        assertThat(get(rating, worker).getStatusCode().value()).isEqualTo(403);
        assertThat(status(ticket, customer, "CLOSED", "RE_OPENED", null).getStatusCode().value()).isEqualTo(200);
        assertThat(get("/ticket?ticketNo=" + ticket, customer).getBody().at("/data/resolvedAt").isNull()).isTrue();
        var history = get("/ticket/history?ticketNo=" + ticket, customer).getBody().at("/data/data");
        assertThat(history).extracting(item -> item.path("status").asText())
                .containsExactly("OPEN", "ASSIGNED", "IN_PROGRESS", "RESOLVED", "CLOSED", "RE_OPENED");
        assertThat(history.get(3).path("resolutionComment").asText()).isEqualTo("Fixed a login issue");
        assertThat(get("/ticket/history?ticketNo=" + ticket, other).getStatusCode().value()).isEqualTo(404);
        assertThat(get("/ticket/all?status=RE_OPENED", customer).getBody().at("/data/data/0/ticketNumber").asText())
                .isEqualTo(ticket);
        assertThat(status(ticket, worker, "RE_OPENED", "RESOLVED", "Fixed again").getStatusCode().value()).isEqualTo(200);
        assertThat(post(rating, customer, Map.of("rating", 5)).getStatusCode().value()).isEqualTo(409);
    }

    @Test
    void creationAndAssignmentHandleConcurrentRequestsAndStaleUpdates() {
        Customer owner = customer(email());
        Users first = staff(RoleType.AGENT);
        Users next = staff(RoleType.AGENT);
        Users manager = staff(RoleType.MANAGER);
        String key = UUID.randomUUID().toString();
        String customer = customerToken(owner);
        String supervisor = staffToken(manager);
        var body = Map.of("subject", "Duplicate submission", "description", "Example", "category", "BILLING");
        var left = CompletableFuture.supplyAsync(() -> request(HttpMethod.POST, "/ticket/open-ticket", customer, body, key));
        var right = request(HttpMethod.POST, "/ticket/open-ticket", customer, body, key);
        String ticket = field(left.join(), "ticketNumber");
        assertThat(ticket).isNotBlank().isEqualTo(field(right, "ticketNumber"));
        verify(mail, times(1)).send(any(SimpleMailMessage.class));
        assertThat(request(HttpMethod.POST, "/ticket/open-ticket", customer,
                Map.of("subject", "Different", "description", "Example"), key).getStatusCode().value()).isEqualTo(409);
        assertThat(open(customer, "Duplicate submission")).isNotEqualTo(ticket);

        var firstAssign = Map.of("ticketNo", ticket, "agentId", first.getId());
        var nextAssign = Map.of("ticketNo", ticket, "agentId", next.getId());
        var competing = CompletableFuture.supplyAsync(() -> post("/assign", supervisor, firstAssign));
        var second = post("/assign", supervisor, nextAssign);
        assertThat(java.util.List.of(competing.join().getStatusCode().value(), second.getStatusCode().value()))
                .containsExactlyInAnyOrder(201, 409);
        long winner = get("/ticket?ticketNo=" + ticket, supervisor).getBody().at("/data/assignedAgentId").asLong();
        long loser = winner == first.getId() ? next.getId() : first.getId();
        assertThat(post("/assign/escalate", supervisor,
                Map.of("ticketNo", ticket, "agentId", loser, "expectedAgentId", loser)).getStatusCode().value())
                .isEqualTo(409);
        assertThat(post("/assign/escalate", supervisor,
                Map.of("ticketNo", ticket, "agentId", loser, "expectedAgentId", winner)).getStatusCode().value())
                .isEqualTo(201);
        assertThat(post("/assign/escalate", supervisor,
                Map.of("ticketNo", ticket, "agentId", winner, "expectedAgentId", loser)).getStatusCode().value())
                .isEqualTo(201);
    }

    @Test
    void mailFailureLeavesCreatedAssignedAndResolvedTicketsCommitted() {
        Customer owner = customer(email());
        Users manager = staff(RoleType.MANAGER);
        Users agent = staff(RoleType.AGENT);
        doThrow(new MailSendException("test mail failure")).when(mail).send(any(SimpleMailMessage.class));

        String ticket = open(customerToken(owner), "Mail failure " + UUID.randomUUID());
        assertThat(post("/assign", staffToken(manager), Map.of("ticketNo", ticket, "agentId", agent.getId()))
                .getStatusCode().value()).isEqualTo(201);
        assertThat(status(ticket, staffToken(agent), "ASSIGNED", "RESOLVED", "Fixed").getStatusCode().value())
                .isEqualTo(200);
        assertThat(get("/ticket?ticketNo=" + ticket, customerToken(owner)).getBody().at("/data/ticketStatus").asText())
                .isEqualTo("RESOLVED");
        verify(mail, times(3)).send(any(SimpleMailMessage.class));
    }

    @Test
    void managerQueueFiltersAndPaginatesAndAgentDirectoryIncludesUnassignedAgents() {
        Customer owner = customer(email());
        Users manager = staff(RoleType.MANAGER);
        Users agent = staff(RoleType.AGENT);
        Users available = staff(RoleType.AGENT);
        String managerToken = staffToken(manager);
        String customer = customerToken(owner);
        String pattern = UUID.randomUUID().toString();
        String first = open(customer, pattern + " Alpha");
        String second = open(customer, pattern + " Beta");
        post("/assign", managerToken, Map.of("ticketNo", first, "agentId", agent.getId()));
        request(HttpMethod.PATCH, "/ticket/set-priority", managerToken, Map.of("ticketNo", first, "priority", "HIGH"));

        String queue = "/ticket/queue?q=" + pattern + "&name=subject&sortDirection=asc&size=1";
        var paged = get(queue, managerToken).getBody().path("data");
        assertThat(paged.path("totalElements").asInt()).isEqualTo(2);
        assertThat(paged.at("/data/0/ticketNumber").asText()).isEqualTo(first);
        assertThat(get(queue + "&page=1", managerToken).getBody().at("/data/data/0/ticketNumber").asText()).isEqualTo(second);
        assertThat(get(queue + "&category=TECHNICAL&status=ASSIGNED&priority=HIGH&agentId=" + agent.getId(),
                managerToken).getBody().at("/data/data/0/ticketNumber").asText()).isEqualTo(first);
        assertThat(get(queue + "&unassigned=true", managerToken).getBody().at("/data/data/0/ticketNumber").asText())
                .isEqualTo(second);
        assertThat(get(queue, staffToken(agent)).getStatusCode().value()).isEqualTo(403);
        assertThat(get("/ticket/queue?name=password", managerToken).getStatusCode().value()).isEqualTo(400);
        assertThat(get("/ticket/queue?q=%25", managerToken).getBody().at("/data/data").isEmpty()).isTrue();
        var directory = get("/user/agents?size=100", managerToken).getBody().at("/data/data");
        assertThat(directory).anySatisfy(item -> {
            assertThat(item.path("agentId").asLong()).isEqualTo(available.getId());
            assertThat(item.path("ticketsAssigned").isEmpty()).isTrue();
        });
        var api = get("/v3/api-docs", null).getBody();
        assertThat(api.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
        var statusOperation = api.path("paths").path("/ticket/status").path("patch");
        assertThat(statusOperation.path("responses").path("200").path("content").isEmpty()).isFalse();
    }

    @Test
    void liveAssignmentAndStatusUpdatesReachOnlyTheAuthorizedQueues() throws Exception {
        Customer owner = customer(email());
        Users first = staff(RoleType.AGENT);
        Users next = staff(RoleType.AGENT);
        Users manager = staff(RoleType.MANAGER);
        String managerToken = staffToken(manager);
        try (StompPeer managerSocket = new StompPeer(); StompPeer ownerSocket = new StompPeer();
             StompPeer oldSocket = new StompPeer(); StompPeer newSocket = new StompPeer()) {
            managerSocket.connect(managerToken);
            managerSocket.send("SUBSCRIBE\nid:manager\ndestination:/topic/manager\n\n");
            awaitBrokerSubscription("/topic/manager");
            privateSubscription(ownerSocket, customerToken(owner), "customer:" + owner.getId());
            privateSubscription(oldSocket, staffToken(first), "employee:" + first.getId());
            privateSubscription(newSocket, staffToken(next), "employee:" + next.getId());

            String ticket = open(customerToken(owner), "Live workflow " + UUID.randomUUID());
            assertThat(managerSocket.receive()).contains("\"type\":\"CREATED\"", ticket);
            assertThat(ownerSocket.receive()).contains("\"type\":\"CREATED\"", ticket);
            assertThat(post("/assign", managerToken, Map.of("ticketNo", ticket, "agentId", first.getId()))
                    .getStatusCode().value()).isEqualTo(201);
            assertThat(managerSocket.receive()).contains("\"type\":\"ASSIGNED\"", ticket);
            assertThat(ownerSocket.receive()).contains("\"type\":\"ASSIGNED\"", ticket);
            assertThat(oldSocket.receive()).contains("\"type\":\"ASSIGNED\"", ticket);
            assertThat(post("/assign/escalate", managerToken, Map.of("ticketNo", ticket, "agentId", next.getId()))
                    .getStatusCode().value()).isEqualTo(201);
            assertThat(managerSocket.receive()).contains("\"type\":\"REASSIGNED\"", ticket);
            assertThat(ownerSocket.receive()).contains("\"type\":\"REASSIGNED\"", ticket);
            assertThat(oldSocket.receive()).contains("\"type\":\"REMOVED\"", ticket).doesNotContain("subject");
            assertThat(newSocket.receive()).contains("\"type\":\"REASSIGNED\"", ticket);
            assertThat(status(ticket, staffToken(first), "ASSIGNED", "RESOLVED", "Unauthorized").getStatusCode().value())
                    .isEqualTo(404);
            assertThat(status(ticket, staffToken(next), "ASSIGNED", "RESOLVED", "Fixed").getStatusCode().value())
                    .isEqualTo(200);
            assertThat(managerSocket.receive()).contains("\"status\":\"RESOLVED\"", ticket);
            assertThat(ownerSocket.receive()).contains("\"type\":\"STATUS_CHANGED\"", ticket);
            assertThat(newSocket.receive()).contains("\"type\":\"STATUS_CHANGED\"", ticket);
            assertThat(oldSocket.frames.poll(800, TimeUnit.MILLISECONDS)).isNull();
        }
        try (StompPeer invalid = new StompPeer()) {
            invalid.connect(staffToken(first));
            invalid.send("SUBSCRIBE\nid:foreign\ndestination:/user/employee:" + next.getId() + "/queue/tickets\n\n");
            assertThat(invalid.receive()).startsWith("ERROR");
        }
    }

    private void privateSubscription(StompPeer peer, String token, String identity) throws InterruptedException {
        peer.connect(token);
        peer.send("SUBSCRIBE\nid:private\ndestination:/user/queue/tickets\n\n");
        await().atMost(Duration.ofSeconds(5)).until(() -> socketUsers.getUser(identity) != null);
        String sessionId = socketUsers.getUser(identity).getSessions().iterator().next().getId();
        awaitBrokerSubscription("/queue/tickets-user" + sessionId);
    }

    @Test
    void conversationsPersistOrderedMessagesAndEnforceRetriesAndTicketStatus() {
        Customer owner = customer(email());
        Customer outsider = customer(email());
        Users agent = staff(RoleType.AGENT);
        Users manager = staff(RoleType.MANAGER);
        String ownerToken = customerToken(owner);
        String agentToken = staffToken(agent);
        String managerToken = staffToken(manager);
        Ticket ticket = ticket(owner, TicketStatus.ASSIGNED);
        assignment(ticket, agent, true);
        String path = "/chat/messages?ticketNo=" + ticket.getTicketNo();
        assertThat(get(path, customerToken(outsider)).getStatusCode().value()).isEqualTo(404);
        assertThat(get(path, ownerToken).getBody().at("/data/data").isEmpty()).isTrue();

        String retryId = UUID.randomUUID().toString();
        var submission = Map.of("message", "The issue persists", "clientMessageId", retryId);
        var pendingRetry = CompletableFuture.supplyAsync(() -> post(path, ownerToken, submission));
        var send = post(path, ownerToken, submission);
        assertThat(send.getStatusCode().value()).isEqualTo(201);
        long firstId = send.getBody().at("/data/id").asLong();
        assertThat(firstId).isPositive().isEqualTo(pendingRetry.join().getBody().at("/data/id").asLong());
        assertThat(send.getBody().at("/data/sender/accountType").asText()).isEqualTo("CUSTOMER");
        assertThat(send.getBody().at("/data/createdAt").isTextual()).isTrue();
        assertThat(post(path, ownerToken, Map.of("message", "Different text", "clientMessageId", retryId))
                .getStatusCode().value()).isEqualTo(409);
        assertThat(post(path, customerToken(outsider), Map.of("message", "Unauthorized"))
                .getStatusCode().value()).isEqualTo(404);

        var reply = post(path, agentToken, Map.of("message", "Looking into it", "clientMessageId", retryId));
        assertThat(reply.getStatusCode().value()).isEqualTo(201);
        assertThat(reply.getBody().at("/data/sender/role").asText()).isEqualTo("AGENT");
        long secondId = reply.getBody().at("/data/id").asLong();
        var page = get(path + "&size=1", managerToken).getBody().path("data");
        assertThat(page.path("hasMore").asBoolean()).isTrue();
        assertThat(page.path("nextAfterId").asLong()).isEqualTo(firstId);
        assertThat(page.at("/data/0/message").asText()).isEqualTo("The issue persists");
        var catchup = get(path + "&afterId=" + firstId, ownerToken).getBody().path("data");
        assertThat(catchup.path("hasMore").asBoolean()).isFalse();
        assertThat(catchup.at("/data/0/id").asLong()).isEqualTo(secondId);

        assertThat(status(ticket.getTicketNo(), agentToken, "ASSIGNED", "RESOLVED", "Fixed").getStatusCode().value())
                .isEqualTo(200);
        assertThat(post(path, ownerToken, Map.of("message", "New message on resolved ticket"))
                .getStatusCode().value()).isEqualTo(409);
        assertThat(status(ticket.getTicketNo(), ownerToken, "RESOLVED", "CLOSED", null).getStatusCode().value())
                .isEqualTo(200);
        assertThat(post(path, agentToken, Map.of("message", "New message on closed ticket"))
                .getStatusCode().value()).isEqualTo(409);
        assertThat(get(path, agentToken).getBody().at("/data/data").size()).isEqualTo(2);
        assertThat(status(ticket.getTicketNo(), ownerToken, "CLOSED", "RE_OPENED", null).getStatusCode().value())
                .isEqualTo(200);
        assertThat(post(path, managerToken, Map.of("message", "I can help")).getStatusCode().value()).isEqualTo(201);
    }

    @Test
    void existingChatRoutePersistsAnOptionalFirstMessageAndPublishesTheApi() {
        Customer owner = customer(email());
        String token = customerToken(owner);
        String ticket = open(token, "Conversation " + UUID.randomUUID());
        assertThat(post("/chat", token, Map.of("ticketNo", ticket, "message", "First message")).getStatusCode().value())
                .isEqualTo(201);
        assertThat(post("/chat", token, Map.of("ticketNo", ticket, "message", "Duplicate")).getStatusCode().value())
                .isEqualTo(409);
        assertThat(get("/chat/messages?ticketNo=" + ticket, token).getBody().at("/data/data/0/message").asText())
                .isEqualTo("First message");

        var paths = get("/v3/api-docs", null).getBody().path("paths");
        assertThat(paths.path("/chat/messages").has("get")).isTrue();
        assertThat(paths.path("/attachments").path("post").at("/requestBody/content").has("multipart/form-data")).isTrue();
        assertThat(paths.path("/attachments/{id}/download").path("get")
                .at("/responses/200/content").has("application/octet-stream")).isTrue();
    }

    @Test
    void liveConversationsRecheckAssignmentsAndSupportReconnectCatchup() throws Exception {
        Customer owner = customer(email());
        Customer outsider = customer(email());
        Users previous = staff(RoleType.AGENT);
        Users next = staff(RoleType.AGENT);
        Users manager = staff(RoleType.MANAGER);
        String ticket = open(customerToken(owner), "Chat socket " + UUID.randomUUID());
        String destination = "/topic/conversations/" + ticket;
        String path = "/chat/messages?ticketNo=" + ticket;
        assertThat(post("/assign", staffToken(manager), Map.of("ticketNo", ticket, "agentId", previous.getId()))
                .getStatusCode().value()).isEqualTo(201);

        try (StompPeer denied = new StompPeer()) {
            denied.connect(customerToken(outsider));
            denied.send("SUBSCRIBE\nid:denied\ndestination:" + destination + "\n\n");
            assertThat(denied.receive()).startsWith("ERROR");
        }
        try (StompPeer wildcard = new StompPeer()) {
            wildcard.connect(staffToken(manager));
            wildcard.send("SUBSCRIBE\nid:denied\ndestination:/topic/conversations/*\n\n");
            assertThat(wildcard.receive()).startsWith("ERROR");
        }
        try (StompPeer firstAgent = new StompPeer(); StompPeer ownerSocket = new StompPeer();
             StompPeer managerSocket = new StompPeer()) {
            conversationSubscription(firstAgent, staffToken(previous), destination, 1);
            conversationSubscription(ownerSocket, customerToken(owner), destination, 2);
            conversationSubscription(managerSocket, staffToken(manager), destination, 3);
            long firstId = post(path, customerToken(owner), Map.of("message", "Before reassignment"))
                    .getBody().at("/data/id").asLong();
            assertThat(firstAgent.receive()).contains("MESSAGE_CREATED", "Before reassignment");
            assertThat(ownerSocket.receive()).contains("MESSAGE_CREATED", "Before reassignment");
            assertThat(managerSocket.receive()).contains("MESSAGE_CREATED", "Before reassignment");

            assertThat(post("/assign/escalate", staffToken(manager), Map.of("ticketNo", ticket, "agentId", next.getId()))
                    .getStatusCode().value()).isEqualTo(201);
            assertThat(post(path, staffToken(previous), Map.of("message", "Former agent")).getStatusCode().value())
                    .isEqualTo(404);
            assertThat(get(path, staffToken(previous)).getStatusCode().value()).isEqualTo(404);
            assertThat(post(path, staffToken(next), Map.of("message", "Missed while disconnected")).getStatusCode().value())
                    .isEqualTo(201);
            assertThat(ownerSocket.receive()).contains("Missed while disconnected");
            assertThat(managerSocket.receive()).contains("Missed while disconnected");
            assertThat(firstAgent.frames.poll(500, TimeUnit.MILLISECONDS)).isNull();

            try (StompPeer reconnected = new StompPeer()) {
                conversationSubscription(reconnected, staffToken(next), destination, 4);
                var missed = get(path + "&afterId=" + firstId, staffToken(next)).getBody().at("/data/data");
                assertThat(missed.size()).isEqualTo(1);
                assertThat(missed.get(0).path("message").asText()).isEqualTo("Missed while disconnected");
                assertThat(upload(ticket, customerToken(owner), null, "live.txt", "text/plain", bytes("private bytes"))
                        .getStatusCode().value()).isEqualTo(201);
                assertThat(reconnected.receive()).contains("ATTACHMENT_ADDED", "live.txt").doesNotContain("private bytes");
                assertThat(firstAgent.frames.poll(500, TimeUnit.MILLISECONDS)).isNull();
            }
        }
    }

    @Test
    void privateAttachmentsDownloadExactBytesAndValidateTicketAndMessageOwnership() throws Exception {
        Customer owner = customer(email());
        Customer other = customer(email());
        Users manager = staff(RoleType.MANAGER);
        Users agent = staff(RoleType.AGENT);
        String token = customerToken(owner);
        String assigned = staffToken(agent);
        String ticket = open(token, "Files " + UUID.randomUUID());
        String otherTicket = open(token, "Other ticket " + UUID.randomUUID());
        var message = post("/chat/messages?ticketNo=" + ticket, token, Map.of("message", "See the log"));
        long messageId = message.getBody().at("/data/id").asLong();
        byte[] text = bytes("2026-12-16 log entry");
        var uploaded = upload(ticket, token, messageId, "server.log", "text/plain", text);
        assertThat(uploaded.getStatusCode().value()).isEqualTo(201);
        String id = field(uploaded, "id");
        assertThat(uploaded.getBody().at("/data/messageId").asLong()).isEqualTo(messageId);
        assertThat(uploaded.getBody().at("/data/sizeBytes").asLong()).isEqualTo(text.length);
        assertThat(field(uploaded, "createdAt")).isNotBlank();
        var png = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB),
                "PNG", png);
        assertThat(upload(ticket, token, null, "screenshot.png", "image/png", png.toByteArray())
                .getStatusCode().value()).isEqualTo(201);

        var list = get("/attachments?ticketNo=" + ticket + "&messageId=" + messageId, staffToken(manager));
        assertThat(list.getBody().at("/data/data/0/id").asText()).isEqualTo(id);
        var download = download(ticket, id, token);
        assertThat(download.getStatusCode().value()).isEqualTo(200);
        assertThat(download.getBody()).isEqualTo(text);
        assertThat(download.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
        assertThat(download.getHeaders().getContentDisposition().getFilename()).isEqualTo("server.log");
        assertThat(download.getHeaders().getCacheControl()).isEqualTo("no-store");
        assertThat(download.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(download(ticket, id, null).getStatusCode().value()).isEqualTo(401);
        assertThat(download(ticket, id, customerToken(other)).getStatusCode().value()).isEqualTo(404);
        assertThat(download(otherTicket, id, token).getStatusCode().value()).isEqualTo(404);
        assertThat(download(ticket, id, assigned).getStatusCode().value()).isEqualTo(404);
        assertThat(upload(otherTicket, token, messageId, "log.txt", "text/plain", text)
                .getStatusCode().value()).isEqualTo(404);

        post("/assign", staffToken(manager), Map.of("ticketNo", ticket, "agentId", agent.getId()));
        assertThat(download(ticket, id, assigned).getStatusCode().value()).isEqualTo(200);
        assertThat(upload(ticket, assigned, messageId, "log.txt", "text/plain", text)
                .getStatusCode().value()).isEqualTo(403);
        assertThat(status(ticket, assigned, "ASSIGNED", "RESOLVED", "Fixed").getStatusCode().value()).isEqualTo(200);
        assertThat(upload(ticket, token, null, "log.txt", "text/plain", text).getStatusCode().value()).isEqualTo(409);
        assertThat(status(ticket, token, "RESOLVED", "CLOSED", null).getStatusCode().value()).isEqualTo(200);
        assertThat(download(ticket, id, assigned).getStatusCode().value()).isEqualTo(200);
        assertThat(get("/attachments?ticketNo=" + ticket, customerToken(other)).getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void attachmentsRejectInvalidAndOversizedUploadsAndEnforceQuotas() {
        String token = customerToken(customer(email()));
        String ticket = open(token, "Quota " + UUID.randomUUID());
        String another = open(token, "Quota second " + UUID.randomUUID());
        byte[] text = bytes("safe contents");
        assertThat(upload(ticket, token, null, "../private.txt", "text/plain", text).getStatusCode().value()).isEqualTo(400);
        assertThat(upload(ticket, token, null, "fake.png", "image/png", text).getStatusCode().value()).isEqualTo(415);
        assertThat(upload(ticket, token, null, "script.svg", "image/svg+xml", text).getStatusCode().value()).isEqualTo(415);
        assertThat(upload(ticket, token, null, "binary.txt", "text/plain", new byte[]{(byte) 0xff})
                .getStatusCode().value()).isEqualTo(415);
        assertThat(upload(ticket, token, null, "empty.log", "text/plain", new byte[0]).getStatusCode().value()).isEqualTo(400);
        var oversized = upload(ticket, token, null, "large.log", "text/plain", new byte[130 * 1024]);
        assertThat(oversized.getStatusCode().value()).isEqualTo(413);
        assertThat(oversized.getBody().at("/errors/0/statusCode").asInt()).isEqualTo(413);
        assertThat(get("/attachments?ticketNo=" + ticket, token).getBody().at("/data/data").isEmpty()).isTrue();

        for (int i = 0; i < 3; i++) {
            assertThat(upload(ticket, token, null, "log-" + i + ".txt", "text/plain", text)
                    .getStatusCode().value()).isEqualTo(201);
        }
        assertThat(upload(ticket, token, null, "ticket-quota.txt", "text/plain", text).getStatusCode().value()).isEqualTo(413);
        assertThat(upload(another, token, null, "last.txt", "text/plain", text).getStatusCode().value()).isEqualTo(201);
        assertThat(upload(another, token, null, "account-quota.txt", "text/plain", text).getStatusCode().value())
                .isEqualTo(413);
    }

    private void conversationSubscription(StompPeer peer, String token, String destination, int subscribers)
            throws InterruptedException {
        peer.connect(token);
        peer.send("SUBSCRIBE\nid:conversation\ndestination:" + destination + "\n\n");
        var headers = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        headers.setDestination(destination);
        var probe = MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
        await().atMost(Duration.ofSeconds(5)).until(() ->
                broker.getSubscriptionRegistry().findSubscriptions(probe).size() == subscribers);
    }

    private ResponseEntity<JsonNode> upload(String ticket, String token, Long messageId, String fileName,
                                             String mimeType, byte[] content) {
        var file = new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return fileName;
            }
        };
        var partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.parseMediaType(mimeType));
        var parts = new LinkedMultiValueMap<String, Object>();
        parts.add("file", new HttpEntity<>(file, partHeaders));
        var headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        String path = "/attachments?ticketNo=" + ticket + (messageId == null ? "" : "&messageId=" + messageId);
        return http.exchange(URI.create("http://127.0.0.1:" + port + BASE + path), HttpMethod.POST,
                new HttpEntity<>(parts, headers), JsonNode.class);
    }

    private ResponseEntity<byte[]> download(String ticket, String id, String token) {
        var headers = new HttpHeaders();
        headers.setAccept(java.util.List.of(MediaType.APPLICATION_OCTET_STREAM));
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return http.exchange(URI.create("http://127.0.0.1:" + port + BASE + "/attachments/" + id + "/download?ticketNo=" + ticket),
                HttpMethod.GET, new HttpEntity<>(headers), byte[].class);
    }

    private byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private void awaitBrokerSubscription(String destination) {
        var headers = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        headers.setDestination(destination);
        var probe = MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
        await().atMost(Duration.ofSeconds(5)).until(() -> !broker.getSubscriptionRegistry().findSubscriptions(probe).isEmpty());
    }

    private String open(String token, String subject) {
        var response = post("/ticket/open-ticket", token,
                Map.of("subject", subject, "description", "Ticket details", "category", "TECHNICAL"));
        assertThat(response.getStatusCode().value()).isEqualTo(201);
        return field(response, "ticketNumber");
    }

    private ResponseEntity<JsonNode> status(String ticket, String token, String expected, String target, String comment) {
        var body = new java.util.HashMap<String, String>();
        body.put("expectedStatus", expected);
        body.put("status", target);
        if (comment != null) {
            body.put("resolutionComment", comment);
        }
        return request(HttpMethod.PATCH, "/ticket/status?ticketNo=" + ticket, token, body);
    }

    private String field(ResponseEntity<JsonNode> response, String name) {
        return response.getBody().path("data").path(name).asText();
    }

    private Users staff(RoleType role) {
        return users.save(Users.builder().username(email()).role(role).isEnabled(true)
                .password(passwordEncoder.encode(PASSWORD)).build());
    }

    private Customer customer(String email) {
        return customers.save(Customer.builder().username(email).role(RoleType.CUSTOMER).isEnabled(true)
                .password(passwordEncoder.encode(PASSWORD)).build());
    }

    private Ticket ticket(Customer owner, TicketStatus status) {
        String number = UUID.randomUUID().toString();
        return tickets.save(Ticket.builder().ticketNo(number).subject(number).description("Private details")
                .customer(owner).priority(Priority.LOW).ticketStatus(status).build());
    }

    private void assignment(Ticket ticket, Users agent, boolean current) {
        assignments.save(TicketAssignment.builder().ticket(ticket).agent(agent).assignedBy(agent)
                .isCurrentAgent(current)
                .ticketAssignmentStatus(current ? TicketAssignmentStatus.ACTIVE : TicketAssignmentStatus.ESCALATED)
                .build());
    }

    private String email() {
        return UUID.randomUUID() + "@example.invalid";
    }

    private String customerToken(Customer customer) {
        return jwt.generateJwtToken(customer.getUsername(), AccountType.CUSTOMER);
    }

    private String staffToken(Users user) {
        return jwt.generateJwtToken(user.getUsername(), AccountType.EMPLOYEE);
    }

    private final class StompPeer implements WebSocket.Listener, AutoCloseable {
        private final BlockingQueue<String> frames = new LinkedBlockingQueue<>();
        private final StringBuilder incoming = new StringBuilder();
        private final WebSocket socket = HttpClient.newHttpClient().newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .buildAsync(URI.create("ws://127.0.0.1:" + port + BASE + "/ws"), this).join();

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            incoming.append(data);
            if (last) {
                frames.add(incoming.toString());
                incoming.setLength(0);
            }
            webSocket.request(1);
            return null;
        }

        private void connect(String token) throws InterruptedException {
            send("CONNECT\naccept-version:1.2\nhost:localhost\nAuthorization:Bearer " + token + "\n\n");
            assertThat(receive()).startsWith("CONNECTED");
        }

        private void send(String frame) {
            socket.sendText(frame + FRAME_END, true).join();
        }

        private String receive() throws InterruptedException {
            return frames.poll(5, TimeUnit.SECONDS);
        }

        @Override
        public void close() {
            socket.abort();
        }
    }
}
