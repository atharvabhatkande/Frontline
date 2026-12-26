package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.InvitationRequest;
import com.atharva.frontline.dto.response.InvitationResponse;
import com.atharva.frontline.dto.response.InvitationSummary;
import com.atharva.frontline.dto.response.PageResponse;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.Invitation;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.RoleType;
import com.atharva.frontline.exception.AuthenticationException;
import com.atharva.frontline.exception.ForbiddenException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.repository.InvitationRepository;
import com.atharva.frontline.security.AccountType;
import com.atharva.frontline.security.OpaqueToken;
import com.atharva.frontline.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

import static com.atharva.frontline.constants.AuthConstants.EMAIL_SENT;
import static com.atharva.frontline.constants.AuthConstants.VERIFY_CODE;

@Service
@RequiredArgsConstructor
public class InvitationService {
    private final JavaMailSender mailSender;
    private final InvitationRepository invitations;

    @Value("${spring.mail.username}")
    private String senderEmail;

    @Value("${frontline.invitation.registration-url:}")
    private String registrationUrl;

    @Transactional
    public InvitationResponse sendInvitation(InvitationRequest request, Users inviter) {
        if (!canInvite(inviter, request.getRole())) {
            throw new ForbiddenException("You cannot invite this role");
        }

        String code = OpaqueToken.generate();
        invitations.save(Invitation.builder()
                .username(request.getEmail())
                .code(OpaqueToken.digest(code))
                .expireAt(Instant.now().plusSeconds(3000))
                .invitedBy(inviter)
                .role(request.getRole())
                .build());

        SimpleMailMessage message = new SimpleMailMessage();
        message.setSubject("Frontline invitation");
        message.setFrom(senderEmail);
        message.setTo(request.getEmail());
        String link = registrationUrl.isBlank() ? "" : "Register at " + registrationUrl + "\n\n";
        message.setText(link + "Your invitation code: " + code);
        mailSender.send(message);
        return InvitationResponse.builder().message(EMAIL_SENT).build();
    }

    @Transactional(readOnly = true)
    public PageResponse<InvitationSummary> pending(Users actor, int page, int size) {
        var pageable = Paging.request(page, size, "id", "desc", Set.of("id"));
        var now = Instant.now();
        var found = actor.getRole() == RoleType.SUPER_ADMIN ? invitations.findByExpireAtAfter(now, pageable)
                : invitations.findByInvitedBy_IdAndExpireAtAfter(actor.getId(), now, pageable);
        return Paging.response(found.map(invitation -> new InvitationSummary(invitation.getId(), invitation.getUsername(),
                invitation.getRole(), invitation.getCreatedAt(), invitation.getExpireAt())));
    }

    @Transactional
    public SingleResponse revoke(long id, Users actor) {
        Invitation invitation = invitations.lockById(id).filter(item -> item.getExpireAt().isAfter(Instant.now()))
                .filter(item -> actor.getRole() == RoleType.SUPER_ADMIN || (item.getInvitedBy() != null
                        && Objects.equals(item.getInvitedBy().getId(), actor.getId())))
                .orElseThrow(() -> new NotFoundException("Pending invitation not found"));
        invitations.delete(invitation);
        return SingleResponse.builder().message("Invitation revoked").build();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public RoleType redeem(String username, String code, AccountType type) {
        Invitation invitation = invitations.findByUsernameAndCode(username, OpaqueToken.digest(code))
                .orElseThrow(() -> new AuthenticationException(VERIFY_CODE));
        if (!type.accepts(invitation.getRole()) || !invitation.getExpireAt().isAfter(Instant.now())
                || !canInvite(invitation.getInvitedBy(), invitation.getRole())) {
            throw new AuthenticationException(VERIFY_CODE);
        }
        invitations.delete(invitation);
        return invitation.getRole();
    }

    private boolean canInvite(Users inviter, RoleType role) {
        if (inviter == null || !inviter.isEnabled() || !AccountType.EMPLOYEE.accepts(inviter.getRole())) {
            return false;
        }
        return switch (inviter.getRole()) {
            case AGENT -> role == RoleType.CUSTOMER;
            case MANAGER -> role == RoleType.CUSTOMER || role == RoleType.AGENT;
            case SUPER_ADMIN -> role == RoleType.CUSTOMER || role == RoleType.AGENT || role == RoleType.MANAGER;
            default -> false;
        };
    }
}
