package com.atharva.frontline.controller;

import com.atharva.frontline.dto.request.InvitationRequest;
import com.atharva.frontline.dto.response.ApplicationResponse;
import com.atharva.frontline.dto.response.InvitationResponse;
import com.atharva.frontline.dto.response.InvitationSummary;
import com.atharva.frontline.dto.response.PageResponse;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.service.InvitationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequiredArgsConstructor
@RequestMapping("/invite")
public class InvitationController {
    private final InvitationService invitationService;

    @GetMapping
    public ApplicationResponse<PageResponse<InvitationSummary>> pending(@AuthenticationPrincipal Users actor,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size) {
        return new ApplicationResponse<>(invitationService.pending(actor, page, size));
    }

    @DeleteMapping("/{id}")
    public ApplicationResponse<SingleResponse> revoke(@PathVariable long id, @AuthenticationPrincipal Users actor) {
        return new ApplicationResponse<>(invitationService.revoke(id, actor));
    }
    @PostMapping
    public ResponseEntity<ApplicationResponse<InvitationResponse>> sendInvitation(@Valid @RequestBody InvitationRequest invitationRequest, @AuthenticationPrincipal Users invitedBy){
        ApplicationResponse<InvitationResponse>applicationResponse=new ApplicationResponse<>(invitationService.sendInvitation(invitationRequest,invitedBy));
        return ResponseEntity.status(HttpStatus.CREATED).body(applicationResponse);
    }


}
