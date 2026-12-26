package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.ChatOpenRequest;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.Chat;
import com.atharva.frontline.entity.History;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.exception.AlreadyExistException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.repository.ChatRepository;
import com.atharva.frontline.repository.HistoryRepository;
import com.atharva.frontline.repository.TicketRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

import static com.atharva.frontline.constants.ExceptionConstants.EXIST;
import static com.atharva.frontline.constants.ExceptionConstants.NOT_FOUND;
import static com.atharva.frontline.constants.TicketConstants.CHAT;
import static com.atharva.frontline.constants.TicketConstants.TICKET;

@Service
@RequiredArgsConstructor
public class ChatService {
    private final ChatRepository chatRepository;
    private final TicketRepository ticketRepository;
    private final HistoryRepository historyRepository;

    public SingleResponse openChat(@Valid ChatOpenRequest chatOpenRequest, UserDetails userDetails) {
        Chat chat=chatRepository.findByTicket_TicketNo(chatOpenRequest.getTicketNo())
                .orElse(null);
        if(!Objects.isNull(chat)){
            throw new AlreadyExistException(CHAT+EXIST);
        }

        Ticket ticket=ticketRepository.findByTicketNo(chatOpenRequest.getTicketNo())
                .orElseThrow(()->new NotFoundException(TICKET+NOT_FOUND));
        List<String> roles=userDetails.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        String role= roles.getFirst();

        Chat newChat=Chat.builder()
                .ticket(ticket)
                .isActive(true)
                .build();
        chatRepository.save(newChat);

        History history=History.builder()
                .role(role)
                .message(chatOpenRequest.getMessage())
                .chat(newChat)
                .agent()
                .customer()
                .build();

    }
}
