package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.EmailRequest;
import com.atharva.frontline.dto.request.TicketAssignRequest;
import com.atharva.frontline.dto.response.AgentAssignedTaskResponse;
import com.atharva.frontline.dto.response.PageResponse;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.TicketAssignmentStatus;
import com.atharva.frontline.exception.AlreadyExistException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.mapper.UserMapper;
import com.atharva.frontline.repository.CustomUsersRepository;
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
import java.util.stream.Collectors;

import static com.atharva.frontline.constants.ExceptionConstants.NOT_FOUND;
import static com.atharva.frontline.constants.TicketConstants.*;
import static com.atharva.frontline.enums.RoleType.AGENT;

@Service
@RequiredArgsConstructor
public class TicketAssignmentService {
    private final TicketAssignmentRepository ticketAssignmentRepository;
    private final CustomUsersRepository customUsersRepository;
    private final TicketRepository ticketRepository;
    private final EmailService emailService;

    private final UserMapper userMapper;

    @Transactional
    public SingleResponse assignTicketToAgent(@Valid TicketAssignRequest ticketAssignRequest, Users assignedBy) {
        TicketAssignment ticketAssignment=ticketAssignmentRepository.findByTicket_TicketNoAndAgent_Id(ticketAssignRequest.getTicketNo(),ticketAssignRequest.getAgentId())
                .orElse(null);

        if(!Objects.isNull(ticketAssignment)){
            throw new AlreadyExistException(TICKET_ALREADY_ASSIGNED);
        }

        Users agent=customUsersRepository.findById(ticketAssignRequest.getAgentId())
                .orElseThrow(()->new NotFoundException(AGENT+NOT_FOUND));

        Ticket ticket=ticketRepository.findByTicketNo(ticketAssignRequest.getTicketNo())
                .orElseThrow(()->new NotFoundException(TICKET+NOT_FOUND));

        TicketAssignment newTicketAssignment=TicketAssignment.builder()
                .agent(agent)
                .ticket(ticket)
                .ticketAssignmentStatus(TicketAssignmentStatus.ACTIVE)
                .assignedBy(assignedBy)
                .isCurrentAgent(true)
                .build();
        EmailRequest emailRequest=EmailRequest.builder()
                .message(AGENT_ASSIGNED_MAIL)
                .email(ticket.getCustomer().getUsername())
                .build();
        String message=emailService.sendEmail(emailRequest);
        ticketAssignmentRepository.save(newTicketAssignment);


        return SingleResponse.builder()
                .message(TICKET_ASSIGNED+message)
                .build();
    }

    public PageResponse<AgentAssignedTaskResponse> getAssignedTasks(Users agent, int page, int size, String name, String sortDirection) {

        Sort sort =  sortDirection.equalsIgnoreCase("asc")
                ?Sort.by(name).ascending()
                : Sort.by(name).descending();
        Pageable pageable= PageRequest.of(page,size,sort);

        Page<TicketAssignment> ticketAssignmentPage=ticketAssignmentRepository.findByAgent(agent,pageable);

        List<AgentAssignedTaskResponse>assignedTaskResponses= ticketAssignmentPage.stream().map(userMapper::assignedTaskResponse).toList();

        return new PageResponse<>(assignedTaskResponses,page,size,ticketAssignmentPage.getTotalElements(),ticketAssignmentPage.getTotalPages(),ticketAssignmentPage.isLast());
    }
    @Transactional
    public SingleResponse reAssignTicket(@Valid TicketAssignRequest ticketAssignRequest, Users assignedBy) {

        TicketAssignment ticketAssignment=ticketAssignmentRepository.findByTicket_TicketNoAndIsCurrentAgent(ticketAssignRequest.getTicketNo(),true)
                .orElseThrow(()->new NotFoundException(TICKET_NOT_ASSIGNED));

        ticketAssignment.setCurrentAgent(false);
        ticketAssignmentRepository.save(ticketAssignment);
       return  assignTicketToAgent(ticketAssignRequest,assignedBy);

    }
}
