package com.atharva.frontline.local;

import com.atharva.frontline.dto.request.*;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.RoleType;
import com.atharva.frontline.enums.Priority;
import com.atharva.frontline.enums.TicketCategory;
import com.atharva.frontline.enums.TicketStatus;
import com.atharva.frontline.repository.CustomerRepository;
import com.atharva.frontline.repository.CustomUsersRepository;
import com.atharva.frontline.repository.TicketRepository;
import com.atharva.frontline.service.ChatService;
import com.atharva.frontline.service.TicketAssignmentService;
import com.atharva.frontline.service.TicketRatingService;
import com.atharva.frontline.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("local")
@ConditionalOnProperty(name = "frontline.demo.enabled", havingValue = "true")
@RequiredArgsConstructor
public class LocalDemoData implements ApplicationRunner {
    private final CustomerRepository customers;
    private final CustomUsersRepository users;
    private final TicketRepository records;
    private final PasswordEncoder passwords;
    private final TicketService tickets;
    private final TicketAssignmentService assignments;
    private final ChatService conversations;
    private final TicketRatingService feedback;

    @Value("${frontline.demo.password:}")
    private String password;
    @Value("${spring.datasource.url}")
    private String database;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password.length() < 12 || !database.matches("jdbc:postgresql://(?:127\\.0\\.0\\.1|localhost)(?::[0-9]+)?/frontline_(?:dev|test)(?:\\?.*)?")) {
            throw new IllegalStateException("Demo setup requires an explicit password of at least 12 characters and local frontline_dev or frontline_test");
        }
        String encoded = passwords.encode(password);
        staff("atharvabhatkande", RoleType.SUPER_ADMIN, encoded);
        Users manager = staff("deeppatil", RoleType.MANAGER, encoded);
        Users abid = staff("abidkasu", RoleType.AGENT, encoded);
        Users ghongade = staff("atharvaghongade", RoleType.AGENT, encoded);
        Customer siddhi = customer("siddhijaiswal", "Siddhi", "Jaiswal", encoded);
        Customer prajwal = customer("prajwalgawade", "Prajwal", "Gawade", encoded);

        seed("DEMO-OPEN", siddhi, manager, null, "Update the billing email",
                "Our finance inbox changed. Please update the email address on future invoices.", TicketCategory.BILLING,
                Priority.LOW, TicketStatus.OPEN);
        seed("DEMO-ACTIVE", prajwal, manager, abid, "Account verification emails are delayed",
                "The verification email arrives after the link expires. It happened twice this morning.", TicketCategory.ACCOUNT,
                Priority.HIGH, TicketStatus.IN_PROGRESS);
        seed("DEMO-RESOLVED", siddhi, manager, ghongade, "Export failed for March activity",
                "The report download displayed an error after I selected the March date range.", TicketCategory.TECHNICAL,
                Priority.MEDIUM, TicketStatus.RESOLVED);
        seed("DEMO-CLOSED", prajwal, manager, ghongade, "Restore a missing invoice",
                "The invoice from the previous billing period is missing from the billing history.", TicketCategory.BILLING,
                Priority.LOW, TicketStatus.CLOSED);
    }

    private Users staff(String name, RoleType role, String encoded) {
        String username = name + "@frontline.com";
        return users.findByUsername(username).orElseGet(() ->
                users.save(Users.builder().username(username).role(role).isEnabled(true).password(encoded).build()));
    }

    private Customer customer(String name, String firstName, String lastName, String encoded) {
        String username = name + "@frontline.com";
        return customers.findByUsername(username).orElseGet(() -> customers.save(Customer.builder().username(username)
                .firstName(firstName).lastName(lastName).role(RoleType.CUSTOMER).isEnabled(true).password(encoded).build()));
    }

    private void seed(String key, Customer customer, Users manager, Users agent, String subject, String description,
                      TicketCategory category, Priority priority, TicketStatus target) {
        if (records.findByCustomer_IdAndIdempotencyKey(customer.getId(), key).isPresent()) return;

        String ticketNo = tickets.openTicket(OpenTicketRequest.builder().subject(subject).description(description)
                .category(category).build(), customer, key).ticketNumber();
        if (priority != Priority.LOW) {
            tickets.setPriority(TicketUpdateRequest.builder().ticketNo(ticketNo).priority(priority).build(), manager);
        }
        if (agent == null) return;

        assignments.assignTicketToAgent(TicketAssignRequest.builder().ticketNo(ticketNo).agentId(agent.getId()).build(), manager);
        conversations.send(ticketNo, new ChatMessageRequest("I can reproduce this with my account. Please let me know if you need more details.", null), customer);
        conversations.send(ticketNo, new ChatMessageRequest("Thanks for the details. I am checking this now.", null), agent);
        tickets.changeStatus(ticketNo, new TicketStatusRequest(TicketStatus.ASSIGNED, TicketStatus.IN_PROGRESS, null), agent);
        if (!target.isFinished()) return;

        tickets.changeStatus(ticketNo, new TicketStatusRequest(TicketStatus.IN_PROGRESS, TicketStatus.RESOLVED,
                "The account record was corrected. Please retry from your workspace."), agent);
        if (target == TicketStatus.CLOSED) {
            tickets.changeStatus(ticketNo, new TicketStatusRequest(TicketStatus.RESOLVED, TicketStatus.CLOSED, null), customer);
            feedback.giveFeedback(FeedbackRequest.builder().rating(5).description("The instructions were clear. Thank you!").build(), ticketNo, customer);
        }
    }
}
