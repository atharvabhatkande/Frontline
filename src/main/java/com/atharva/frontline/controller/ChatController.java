package com.atharva.frontline.controller;

import com.atharva.frontline.dto.request.ChatMessageRequest;
import com.atharva.frontline.dto.request.ChatOpenRequest;
import com.atharva.frontline.dto.response.ApplicationResponse;
import com.atharva.frontline.dto.response.ChatMessageResponse;
import com.atharva.frontline.dto.response.ConversationPage;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.service.ChatService;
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
@RequestMapping("/chat")
@Tag(name = "Ticket conversations")
@SecurityRequirement(name = "bearerAuth")
public class ChatController {
    private final ChatService chat;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Open a conversation and optionally send the first message")
    public ApplicationResponse<SingleResponse> open(@Valid @RequestBody ChatOpenRequest request,
            @AuthenticationPrincipal UserDetails actor) {
        return new ApplicationResponse<>(chat.openChat(request, actor));
    }

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Send a message on an active ticket",
            description = "Reuse a clientMessageId UUID when retrying the same message.")
    public ApplicationResponse<ChatMessageResponse> send(@RequestParam String ticketNo,
            @Valid @RequestBody ChatMessageRequest request, @AuthenticationPrincipal UserDetails actor) {
        return new ApplicationResponse<>(chat.send(ticketNo, request, actor));
    }

    @GetMapping("/messages")
    @Operation(summary = "Read or catch up on messages in increasing message ID order",
            description = "Pass the last processed message ID as afterId. Use 0 for the first page.")
    public ApplicationResponse<ConversationPage> messages(@RequestParam String ticketNo,
            @RequestParam(defaultValue = "0") long afterId, @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserDetails actor) {
        return new ApplicationResponse<>(chat.messages(ticketNo, afterId, size, actor));
    }
}
