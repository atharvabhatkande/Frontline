package com.atharva.frontline.service;

import com.atharva.frontline.constants.AuthConstants;
import com.atharva.frontline.dto.request.OpenTicketRequest;
import com.atharva.frontline.dto.request.TicketUpdateRequest;
import com.atharva.frontline.dto.response.*;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.enums.Priority;
import com.atharva.frontline.enums.TicketStatus;
import com.atharva.frontline.events.TicketCreatedEvent;
import com.atharva.frontline.exception.AlreadyExistException;
import com.atharva.frontline.exception.AuthorizationException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.mapper.TicketMapper;
import com.atharva.frontline.repository.TicketAssignmentRepository;
import com.atharva.frontline.repository.TicketRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static com.atharva.frontline.constants.ExceptionConstants.EXIST;
import static com.atharva.frontline.constants.ExceptionConstants.NOT_FOUND;
import static com.atharva.frontline.constants.TicketConstants.*;

@Service
@RequiredArgsConstructor
public class TicketService {
    private final TicketRepository ticketRepository;
    private final TicketAssignmentRepository ticketAssignmentRepository;
    private final TicketMapper ticketMapper;
    private final NotificationService notificationService;

    @Transactional
    public SingleResponse openTicket( OpenTicketRequest openTicketRequest, Customer customer) {
        Ticket ticket=ticketRepository.findBySubjectAndCustomer_Id(openTicketRequest.getSubject(),customer.getId())
                .orElse(null);

        if(!Objects.isNull(ticket)){
            throw new AlreadyExistException(TICKET+EXIST);
        }
        String ticketNo=UUID.randomUUID().toString().toUpperCase().replace("-","").substring(0,10);
        Ticket newTicket=Ticket.builder()
                .subject(openTicketRequest.getSubject())
                .description(openTicketRequest.getDescription())
                .ticketStatus(TicketStatus.OPEN)
                .customer(customer)
                .priority(Priority.LOW)
                .ticketNo(ticketNo)
                .build();

        ticketRepository.save(newTicket);

        TicketCreatedEvent event=TicketCreatedEvent.builder()
                .ticketId(newTicket.getId())
                .ticketNumber(newTicket.getTicketNo())
                .subject(newTicket.getSubject())
                .priority(newTicket.getPriority().name())
                .status(newTicket.getTicketStatus().name())
                .build();
        notificationService.publishTicketCreated(event);

        return SingleResponse.builder()
                .message(TICKET_OPENED)
                .build();
    }

    public TicketResponse getTicketDetails(Customer customer, String ticketNo) {

        Ticket ticket=ticketRepository.findByTicketNo(ticketNo)
                .orElseThrow(()->new NotFoundException(TICKET+NOT_FOUND));

        if(!Objects.equals(customer.getId(),ticket.getCustomer().getId())){
            throw new AuthorizationException(AuthConstants.UNAUTHORIZED);
        }

        TicketAssignment ticketAssignment=ticketAssignmentRepository.findByTicket_TicketNoAndIsCurrentAgent(ticket.getTicketNo(),true)
                .orElse(null);
        String assignedAgent=null;
        if(Objects.isNull(ticketAssignment)){
            assignedAgent=TICKET_NOT_ASSIGNED;
        }

        return ticketMapper.ticketResponse(ticket,assignedAgent);
    }

    public PageResponse<AllTicketResponse> getAllTicket(Customer customer, String status,int page,int size,String name,String sortDirection) {
        Sort sort =  sortDirection.equalsIgnoreCase("asc")
                ?Sort.by(name).ascending()
                : Sort.by(name).descending();
        Pageable pageable= PageRequest.of(page,size,sort);

        if(status==null){
            Page<Ticket>tickets=ticketRepository.findByCustomer_Id(customer.getId(),pageable);
            List<AllTicketResponse>allTicketResponses= tickets
                    .stream()
                    .map(ticketMapper::allTicketResponses)
                    .toList();

            return new PageResponse<>(allTicketResponses,page,size,tickets.getTotalElements(),tickets.getTotalPages(),tickets.isLast());
        }else{

            Page<Ticket> tickets=ticketRepository.findByCustomer_IdAndTicketStatus(customer.getId(),TicketStatus.valueOf(status),pageable);

            List<AllTicketResponse>allTicketResponses= tickets
                    .stream()
                    .map(ticketMapper::allTicketResponses)
                    .toList();

            return new PageResponse<>(allTicketResponses,page,size,tickets.getTotalElements(),tickets.getTotalPages(),tickets.isLast());
        }

    }
    @Transactional
    public SingleResponse setPriority(@Valid TicketUpdateRequest ticketUpdateRequest) {

        Ticket ticket=ticketRepository.findByTicketNo(ticketUpdateRequest.getTicketNo())
                .orElseThrow(()->new NotFoundException(TICKET+NOT_FOUND));

        ticket.setPriority(ticketUpdateRequest.getPriority());
        ticketRepository.save(ticket);
        return SingleResponse.builder()
                .message(TICKET_UPDATED)
                .build();
    }
}
