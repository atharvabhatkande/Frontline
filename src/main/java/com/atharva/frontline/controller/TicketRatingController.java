package com.atharva.frontline.controller;

import com.atharva.frontline.dto.request.FeedbackRequest;
import com.atharva.frontline.dto.response.ApplicationResponse;
import com.atharva.frontline.dto.response.FeedbackResponse;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.service.TicketRatingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/rating")
@Tag(name = "Ticket feedback")
@SecurityRequirement(name = "bearerAuth")
public class TicketRatingController {
    private final TicketRatingService ratings;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit feedback once for a resolved or closed ticket owned by the caller")
    public ApplicationResponse<SingleResponse> giveFeedback(@Valid @RequestBody FeedbackRequest request,
            @RequestParam String ticketNo, @AuthenticationPrincipal Customer customer) {
        return new ApplicationResponse<>(ratings.giveFeedback(request, ticketNo, customer));
    }

    @GetMapping
    @Operation(summary = "Read feedback as the customer who owns the ticket or as a manager")
    public ApplicationResponse<FeedbackResponse> readFeedback(@RequestParam String ticketNo,
            @AuthenticationPrincipal UserDetails actor) {
        return new ApplicationResponse<>(ratings.readFeedback(ticketNo, actor));
    }
}
