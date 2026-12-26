package com.atharva.frontline.service;

import com.atharva.frontline.dto.response.AgentResponse;
import com.atharva.frontline.dto.response.PageResponse;
import com.atharva.frontline.dto.response.StaffAccountResponse;
import com.atharva.frontline.exception.ForbiddenException;
import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.RoleType;
import com.atharva.frontline.mapper.UserMapper;
import com.atharva.frontline.repository.CustomUsersRepository;
import com.atharva.frontline.repository.TicketAssignmentRepository;
import com.atharva.frontline.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {
    private final CustomUsersRepository users;
    private final TicketAssignmentRepository assignments;
    private final UserMapper mapper;

    @Transactional(readOnly = true)
    public PageResponse<StaffAccountResponse> getStaff(Users actor, int page, int size) {
        if (actor.getRole() != RoleType.SUPER_ADMIN) {
            throw new ForbiddenException("Staff directory requires super-admin access");
        }
        var pageable = Paging.request(page, size, "username", "asc", Set.of("username"));
        return Paging.response(users.findByRoleIn(Set.of(RoleType.AGENT, RoleType.MANAGER, RoleType.SUPER_ADMIN), pageable)
                .map(user -> new StaffAccountResponse(user.getId(), user.getUsername(), user.getRole(), user.isEnabled())));
    }

    @Transactional(readOnly = true)
    public PageResponse<AgentResponse> getAllAgents(int page, int size, String sort, String direction) {
        var pageable = Paging.request(page, size, sort, direction, Set.of("id", "username", "createdAt"));
        var agents = users.findByRoleAndIsEnabledTrue(RoleType.AGENT, pageable);
        var current = assignments.findByAgent_IdInAndIsCurrentAgentTrue(agents.map(Users::getId).getContent())
                .stream().collect(Collectors.groupingBy(assignment -> assignment.getAgent().getId()));
        return Paging.response(agents.map(agent -> mapper.agentResponse(agent, current.getOrDefault(agent.getId(), List.of()))));
    }
}
