package com.atharva.frontline.config;

import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.security.BearerAuthenticator;
import com.atharva.frontline.security.TicketAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    public static final String MANAGER_TOPIC = "/topic/manager";
    public static final String TICKET_QUEUE = "/queue/tickets";
    public static final String CONVERSATION_PREFIX = "/topic/conversations/";
    private static final Pattern TICKET_NUMBER = Pattern.compile("[A-Za-z0-9-]{1,100}");

    private final BearerAuthenticator bearerAuthenticator;
    private final TicketAccess ticketAccess;
    private final Map<String, SocketAccount> sessionCredentials = new ConcurrentHashMap<>();

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        // Delivery rechecks PostgreSQL access without using the publishing transaction's connection.
        registry.configureBrokerChannel().taskExecutor().corePoolSize(2).maxPoolSize(2).queueCapacity(256);
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor headers = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (headers == null || headers.getCommand() == null) {
                    return message;
                }

                switch (headers.getCommand()) {
                    case CONNECT, STOMP -> {
                        String bearer = headers.getFirstNativeHeader("Authorization");
                        headers.removeNativeHeader("Authorization");
                        Authentication actor = bearerAuthenticator.authenticate(bearer);
                        String identity = accountIdentity(actor);
                        if (sessionCredentials.putIfAbsent(headers.getSessionId(), new SocketAccount(bearer, identity)) != null) {
                            throw new AccessDeniedException("Session already authenticated");
                        }
                        headers.setUser(() -> identity);
                    }
                    case SUBSCRIBE -> {
                        Authentication actor = activeActor(headers.getSessionId());
                        boolean managerTopic = MANAGER_TOPIC.equals(headers.getDestination()) && isManager(actor);
                        boolean privateQueue = ("/user" + TICKET_QUEUE).equals(headers.getDestination()) && actor != null;
                        if (!managerTopic && !privateQueue && !canReadConversation(headers.getDestination(), actor)) {
                            throw new AccessDeniedException("Subscription denied");
                        }
                    }
                    case UNSUBSCRIBE, DISCONNECT -> { }
                    default -> throw new AccessDeniedException("STOMP command denied");
                }
                return message;
            }
        });
    }

    @Override
    public void configureClientOutboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                var headers = message.getHeaders();
                if (SimpMessageHeaderAccessor.getMessageType(headers) == SimpMessageType.MESSAGE) {
                    String destination = SimpMessageHeaderAccessor.getDestination(headers);
                    String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
                    Authentication actor = activeActor(sessionId);
                    if (MANAGER_TOPIC.equals(destination)) {
                        return isManager(actor) ? message : null;
                    }
                    if (destination != null && destination.startsWith(CONVERSATION_PREFIX)) {
                        return canReadConversation(destination, actor) ? message : null;
                    }
                    return actor != null && (TICKET_QUEUE + "-user" + sessionId).equals(destination) ? message : null;
                }
                return message;
            }
        });
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        sessionCredentials.remove(event.getSessionId());
    }

    private Authentication activeActor(String sessionId) {
        SocketAccount account = sessionId == null ? null : sessionCredentials.get(sessionId);
        if (account == null) {
            return null;
        }
        try {
            Authentication actor = bearerAuthenticator.authenticate(account.bearer());
            return account.identity().equals(accountIdentity(actor)) ? actor : null;
        } catch (AuthenticationException e) {
            return null;
        }
    }

    private boolean isManager(Authentication actor) {
        return actor != null && actor.getAuthorities().stream().anyMatch(authority ->
                "ROLE_MANAGER".equals(authority.getAuthority()) || "ROLE_SUPER_ADMIN".equals(authority.getAuthority()));
    }

    private boolean canReadConversation(String destination, Authentication actor) {
        if (actor == null || destination == null || !destination.startsWith(CONVERSATION_PREFIX)) {
            return false;
        }
        String ticketNo = destination.substring(CONVERSATION_PREFIX.length());
        return TICKET_NUMBER.matcher(ticketNo).matches()
                && ticketAccess.canReadConversation(ticketNo, (UserDetails) actor.getPrincipal());
    }

    private String accountIdentity(Authentication actor) {
        return switch (actor.getPrincipal()) {
            case Customer customer -> "customer:" + customer.getId();
            case Users staff -> "employee:" + staff.getId();
            default -> throw new AccessDeniedException("Account unavailable");
        };
    }

    private record SocketAccount(String bearer, String identity) {}
}
