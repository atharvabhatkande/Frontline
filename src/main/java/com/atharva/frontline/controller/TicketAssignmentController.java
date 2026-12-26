package com.atharva.frontline.controller;

import com.atharva.frontline.dto.request.TicketAssignRequest;
import com.atharva.frontline.dto.response.*;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.TicketStatus;
import com.atharva.frontline.service.TicketAssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/assign")
@Tag(name = "Ticket assignments")
@SecurityRequirement(name = "bearerAuth")
public class TicketAssignmentController {
    private final TicketAssignmentService assignments;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Assign an unassigned ticket to an active agent")
    public ApplicationResponse<SingleResponse> assign(@Valid @RequestBody TicketAssignRequest request,
            @AuthenticationPrincipal Users actor) {
        return new ApplicationResponse<>(assignments.assignTicketToAgent(request, actor));
    }

    @GetMapping("/agent")
    @Operation(summary = "List the signed-in staff member's current assignments")
    public ApplicationResponse<PageResponse<AgentAssignedTaskResponse>> assignedTickets(@AuthenticationPrincipal Users actor,
            @RequestParam(required = false) TicketStatus status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size, @RequestParam(defaultValue = "id") String name,
            @RequestParam(defaultValue = "desc") String sortDirection) {
        return new ApplicationResponse<>(assignments.getAssignedTasks(actor, status, page, size, name, sortDirection));
    }

    @PostMapping("/escalate")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Reassign a ticket", description = "Supply expectedAgentId to reject stale reassignment requests.")
    public ApplicationResponse<SingleResponse> reassign(@Valid @RequestBody TicketAssignRequest request,
            @AuthenticationPrincipal Users actor) {
        return new ApplicationResponse<>(assignments.reAssignTicket(request, actor));
    }
}
