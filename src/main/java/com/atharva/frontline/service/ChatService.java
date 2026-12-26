package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.ChatMessageRequest;
import com.atharva.frontline.dto.request.ChatOpenRequest;
import com.atharva.frontline.dto.response.ChatMessageResponse;
import com.atharva.frontline.dto.response.ConversationPage;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.Chat;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.History;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.events.ConversationEvent;
import com.atharva.frontline.exception.AlreadyExistException;
import com.atharva.frontline.exception.InvalidRequestException;
import com.atharva.frontline.exception.TicketConflictException;
import com.atharva.frontline.repository.ChatRepository;
import com.atharva.frontline.repository.HistoryRepository;
import com.atharva.frontline.security.TicketAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class ChatService {
    private final ChatRepository chats;
    private final HistoryRepository history;
    private final TicketService tickets;
    private final TicketAccess access;
    private final ApplicationEventPublisher events;

    @Transactional
    public SingleResponse openChat(ChatOpenRequest request, UserDetails actor) {
        Ticket ticket = tickets.lockTicket(request.getTicketNo());
        access.requireParticipant(ticket, actor);
        if (chats.findByTicket_TicketNo(ticket.getTicketNo()).isPresent()) {
            throw new AlreadyExistException("Chat already exists");
        }
        if (request.getMessage() != null) {
            append(ticket, newChat(ticket), new ChatMessageRequest(request.getMessage(), null), actor);
        } else {
            newChat(ticket);
        }
        return SingleResponse.builder().message("Chat opened").build();
    }

    @Transactional
    public ChatMessageResponse send(String ticketNo, ChatMessageRequest request, UserDetails actor) {
        Ticket ticket = tickets.lockTicket(ticketNo);
        access.requireParticipant(ticket, actor);
        Chat chat = chats.findByTicket_TicketNo(ticketNo).orElseGet(() -> newChat(ticket));
        return append(ticket, chat, request, actor);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ConversationPage messages(String ticketNo, long afterId, int size, UserDetails actor) {
        Ticket ticket = tickets.requireTicketParticipant(ticketNo, actor);
        if (afterId < 0 || size < 1 || size > 100) {
            throw new InvalidRequestException("afterId must be nonnegative and size must be between 1 and 100");
        }
        Optional<Chat> chat = chats.findByTicket_TicketNo(ticket.getTicketNo());
        if (chat.isEmpty()) {
            return new ConversationPage(List.of(), afterId, false);
        }
        List<History> found = history.findByChat_IdAndIdGreaterThanOrderByIdAsc(chat.get().getId(), afterId,
                PageRequest.of(0, size + 1));
        List<ChatMessageResponse> messages = found.stream().limit(size).map(message -> response(ticket, message)).toList();
        long nextAfterId = messages.isEmpty() ? afterId : messages.getLast().id();
        return new ConversationPage(messages, nextAfterId, found.size() > size);
    }

    private Chat newChat(Ticket ticket) {
        return chats.save(Chat.builder().ticket(ticket).isActive(true).build());
    }

    private ChatMessageResponse append(Ticket ticket, Chat chat, ChatMessageRequest request, UserDetails actor) {
        if (request.message().isBlank()) {
            throw new InvalidRequestException("Message must contain text");
        }
        History replay = replay(chat, request.clientMessageId(), actor).orElse(null);
        if (replay != null) {
            if (!Objects.equals(replay.getMessage(), request.message())) {
                throw new TicketConflictException("Message ID already used for different text");
            }
            return response(ticket, replay);
        }
        if (ticket.getTicketStatus().isFinished()) {
            throw new TicketConflictException("Reopen the ticket before sending messages");
        }
        Customer customer = actor instanceof Customer account ? account : null;
        Users staff = actor instanceof Users account ? account : null;
        String role = customer != null ? customer.getRole().name() : staff.getRole().name();
        History message = history.save(History.builder().chat(chat).message(request.message()).role(role)
                .customer(customer).agent(staff).clientMessageId(request.clientMessageId()).build());
        ChatMessageResponse result = response(ticket, message);
        events.publishEvent(new ConversationEvent(ConversationEvent.Type.MESSAGE_CREATED, ticket.getTicketNo(), result, null));
        return result;
    }

    private Optional<History> replay(Chat chat, UUID clientMessageId, UserDetails actor) {
        if (clientMessageId == null) {
            return Optional.empty();
        }
        if (actor instanceof Customer customer) {
            return history.findByChat_IdAndCustomer_IdAndClientMessageId(chat.getId(), customer.getId(), clientMessageId);
        }
        return history.findByChat_IdAndAgent_IdAndClientMessageId(chat.getId(), ((Users) actor).getId(), clientMessageId);
    }

    private ChatMessageResponse response(Ticket ticket, History message) {
        return new ChatMessageResponse(message.getId(), ticket.getTicketNo(), message.getMessage(), sender(message),
                message.getCreatedAt(), message.getClientMessageId());
    }

    private ChatMessageResponse.Sender sender(History message) {
        Customer customer = message.getCustomer();
        if (customer != null) {
            String name = Stream.of(customer.getFirstName(), customer.getLastName())
                    .filter(part -> part != null && !part.isBlank()).collect(Collectors.joining(" "));
            return new ChatMessageResponse.Sender("CUSTOMER", customer.getId(),
                    name.isEmpty() ? "Customer" : name, message.getRole());
        }
        Users staff = message.getAgent();
        if (staff != null) {
            return new ChatMessageResponse.Sender("EMPLOYEE", staff.getId(), staff.getUsername(), message.getRole());
        }
        return new ChatMessageResponse.Sender("UNKNOWN", null, null, message.getRole());
    }
}
