package com.atharva.frontline.service;

import com.atharva.frontline.dto.response.AgentResponse;
import com.atharva.frontline.dto.response.ErrorResponse;
import com.atharva.frontline.dto.response.PageResponse;
import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.RoleType;
import com.atharva.frontline.mapper.UserMapper;
import com.atharva.frontline.repository.CustomUsersRepository;
import com.atharva.frontline.repository.TicketAssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;


@Service
@RequiredArgsConstructor
public class UserService {

    private final CustomUsersRepository customUsersRepository;
    private final TicketAssignmentRepository ticketAssignmentRepository;
    private final UserMapper userMapper;


    public PageResponse<AgentResponse>getAllAgents(int page, int size, String name, String sortDirection) {
        Sort sort =  sortDirection.equalsIgnoreCase("asc")
                ?Sort.by(name).ascending()
                : Sort.by(name).descending();
        Pageable pageable= PageRequest.of(page,size,sort);
        Page<TicketAssignment> ticketAssignments=ticketAssignmentRepository.findAll(pageable);

        List<AgentResponse>agentResponses=userMapper.agentResponseList(ticketAssignments.getContent());
        return new PageResponse<>(agentResponses,page,size,ticketAssignments.getTotalElements(),ticketAssignments.getTotalPages(),ticketAssignments.isLast());
    }
}
