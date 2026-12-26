package com.atharva.frontline.controller;

import com.atharva.frontline.dto.request.OpenTicketRequest;
import com.atharva.frontline.dto.request.TicketStatusRequest;
import com.atharva.frontline.dto.request.TicketUpdateRequest;
import com.atharva.frontline.dto.response.*;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.Priority;
import com.atharva.frontline.enums.TicketCategory;
import com.atharva.frontline.enums.TicketStatus;
import com.atharva.frontline.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/ticket")
@RequiredArgsConstructor
@Tag(name = "Tickets")
@SecurityRequirement(name = "bearerAuth")
public class TicketController {
    private final TicketService tickets;

    @PostMapping("/open-ticket")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Open a customer ticket", description = "Reuse the optional Idempotency-Key when retrying the same submission.")
    @ApiResponse(responseCode = "201", description = "Ticket created or matching request replayed", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "409", description = "Idempotency key was used for a different request")
    public ApplicationResponse<TicketOpenedResponse> openTicket(@Valid @RequestBody OpenTicketRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String key, @AuthenticationPrincipal Customer customer) {
        return new ApplicationResponse<>(tickets.openTicket(request, customer, key));
    }

    @GetMapping
    @Operation(summary = "Read an authorized ticket", description = "Visible to the owner, current agent, and managers.")
    public ApplicationResponse<TicketResponse> getTicket(@AuthenticationPrincipal UserDetails actor,
            @RequestParam String ticketNo) {
        return new ApplicationResponse<>(tickets.getTicketDetails(actor, ticketNo));
    }

    @GetMapping("/all")
    @Operation(summary = "List the signed-in customer's ticket history")
    public ApplicationResponse<PageResponse<AllTicketResponse>> customerTickets(@AuthenticationPrincipal Customer customer,
            @RequestParam(required = false) TicketStatus status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size, @RequestParam(defaultValue = "id") String name,
            @RequestParam(defaultValue = "desc") String sortDirection) {
        return new ApplicationResponse<>(tickets.getAllTicket(customer, status, page, size, name, sortDirection));
    }

    @GetMapping("/queue")
    @Operation(summary = "Search the manager queue", description = "Managers and super admins can filter by status, priority, category and current assignee. Search matches subject and ticket number.")
    public ApplicationResponse<PageResponse<ManagerTicketResponse>> managerQueue(@AuthenticationPrincipal Users actor,
            @RequestParam(required = false) TicketStatus status, @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) TicketCategory category, @RequestParam(required = false) String q,
            @RequestParam(required = false) Long agentId, @RequestParam(defaultValue = "false") boolean unassigned,
            @RequestParam(defaultValue = "false") boolean assigned,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "5") int size,
            @RequestParam(defaultValue = "id") String name, @RequestParam(defaultValue = "desc") String sortDirection) {
        return new ApplicationResponse<>(tickets.managerQueue(actor, status, priority, category, q, agentId, unassigned, assigned,
                page, size, name, sortDirection));
    }

    @GetMapping("/history")
    @Operation(summary = "Read the status history of an authorized ticket")
    public ApplicationResponse<PageResponse<TicketHistoryResponse>> history(@AuthenticationPrincipal UserDetails actor,
            @RequestParam String ticketNo, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return new ApplicationResponse<>(tickets.history(ticketNo, actor, page, size));
    }

    @PatchMapping("/status")
    @Operation(summary = "Progress, resolve, close or reopen a ticket",
            description = "Supply the last observed status. Resolution requires a comment. Owners and managers can close and reopen.")
    @ApiResponse(responseCode = "200", description = "Current ticket state", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "409", description = "Invalid transition or stale ticket state")
    public ApplicationResponse<TicketResponse> changeStatus(@Valid @RequestBody TicketStatusRequest request,
            @RequestParam String ticketNo, @AuthenticationPrincipal UserDetails actor) {
        return new ApplicationResponse<>(tickets.changeStatus(ticketNo, request, actor));
    }

    @PatchMapping("/set-priority")
    @Operation(summary = "Change a ticket's priority as a manager or super admin")
    public ApplicationResponse<SingleResponse> setPriority(@Valid @RequestBody TicketUpdateRequest request,
            @AuthenticationPrincipal Users actor) {
        return new ApplicationResponse<>(tickets.setPriority(request, actor));
    }
}
