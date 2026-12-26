package com.atharva.frontline.service;

import com.atharva.frontline.dto.response.AttachmentResponse;
import com.atharva.frontline.dto.response.PageResponse;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.History;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.entity.TicketAttachment;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.events.ConversationEvent;
import com.atharva.frontline.exception.ForbiddenException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.exception.PayloadTooLargeException;
import com.atharva.frontline.exception.TicketConflictException;
import com.atharva.frontline.repository.CustomerRepository;
import com.atharva.frontline.repository.CustomUsersRepository;
import com.atharva.frontline.repository.HistoryRepository;
import com.atharva.frontline.repository.TicketAttachmentRepository;
import com.atharva.frontline.security.AccountType;
import com.atharva.frontline.security.TicketAccess;
import com.atharva.frontline.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TicketAttachmentService {
    private final TicketService tickets;
    private final TicketAccess access;
    private final TicketAttachmentRepository attachments;
    private final HistoryRepository messages;
    private final CustomerRepository customers;
    private final CustomUsersRepository staff;
    private final AttachmentValidation validation;
    private final ApplicationEventPublisher events;

    @Value("${frontline.attachments.max-ticket-bytes}")
    private DataSize ticketLimit;
    @Value("${frontline.attachments.max-account-bytes}")
    private DataSize accountLimit;
    @Value("${frontline.attachments.max-ticket-files}")
    private int ticketFiles;
    @Value("${frontline.attachments.max-account-files}")
    private int accountFiles;

    @Transactional
    public AttachmentResponse upload(String ticketNo, Long messageId, MultipartFile file, UserDetails actor) {
        Ticket ticket = tickets.lockTicket(ticketNo);
        access.requireParticipant(ticket, actor);
        if (ticket.getTicketStatus().isFinished()) {
            throw new TicketConflictException("Reopen the ticket before adding attachments");
        }

        Uploader uploader = actor instanceof Customer customer
                ? new Uploader(AccountType.CUSTOMER, customer.getId())
                : new Uploader(AccountType.EMPLOYEE, ((Users) actor).getId());
        if (messageId != null) {
            History message = messageForTicket(messageId, ticket);
            boolean ownsMessage = uploader.type() == AccountType.CUSTOMER
                    ? message.getCustomer() != null && Objects.equals(message.getCustomer().getId(), uploader.id())
                    : message.getAgent() != null && Objects.equals(message.getAgent().getId(), uploader.id());
            if (!ownsMessage) {
                throw new ForbiddenException("Only the message author can attach a file to it");
            }
        }

        AttachmentValidation.Upload upload = validation.validate(file);
        lockUploader(uploader);
        checkQuota(attachments.ticketUsage(ticket.getId()), ticketLimit.toBytes(), ticketFiles, upload.content().length);
        checkQuota(attachments.accountUsage(uploader.type(), uploader.id()), accountLimit.toBytes(), accountFiles,
                upload.content().length);

        TicketAttachment stored = attachments.saveAndFlush(TicketAttachment.builder().id(UUID.randomUUID())
                .ticketId(ticket.getId()).messageId(messageId).fileName(upload.fileName()).contentType(upload.contentType())
                .sizeBytes(upload.content().length).content(upload.content())
                .uploaderType(uploader.type()).uploaderId(uploader.id()).build());
        AttachmentResponse metadata = metadata(stored);
        events.publishEvent(new ConversationEvent(ConversationEvent.Type.ATTACHMENT_ADDED, ticket.getTicketNo(), null, metadata));
        return metadata;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<AttachmentResponse> list(String ticketNo, Long messageId, int page, int size, UserDetails actor) {
        Ticket ticket = tickets.requireTicketParticipant(ticketNo, actor);
        if (messageId != null) {
            messageForTicket(messageId, ticket);
        }
        return Paging.response(attachments.metadata(ticket.getId(), messageId,
                Paging.request(page, size, "createdAt", "asc", Set.of("createdAt"))));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Download download(String ticketNo, UUID id, UserDetails actor) {
        Ticket ticket = tickets.requireTicketParticipant(ticketNo, actor);
        TicketAttachment attachment = attachments.findByIdAndTicketId(id, ticket.getId())
                .orElseThrow(() -> new NotFoundException("Attachment not found"));
        return new Download(metadata(attachment), attachment.getContent());
    }

    private History messageForTicket(Long messageId, Ticket ticket) {
        return messages.findByIdAndChat_Ticket_Id(messageId, ticket.getId())
                .orElseThrow(() -> new NotFoundException("Message not found"));
    }

    private void lockUploader(Uploader uploader) {
        if (uploader.type() == AccountType.CUSTOMER) {
            customers.lockById(uploader.id()).filter(Customer::isEnabled)
                    .orElseThrow(() -> new ForbiddenException("Account unavailable"));
        } else {
            staff.lockById(uploader.id()).filter(Users::isEnabled)
                    .orElseThrow(() -> new ForbiddenException("Account unavailable"));
        }
    }

    private void checkQuota(TicketAttachmentRepository.Usage usage, long maxBytes, int maxFiles, long newBytes) {
        if (usage.getFileCount() >= maxFiles || newBytes > maxBytes - usage.getByteCount()) {
            throw new PayloadTooLargeException("Attachment storage quota exceeded");
        }
    }

    private AttachmentResponse metadata(TicketAttachment attachment) {
        return new AttachmentResponse(attachment.getId(), attachment.getMessageId(), attachment.getFileName(),
                attachment.getContentType(), attachment.getSizeBytes(), attachment.getCreatedAt());
    }

    private record Uploader(AccountType type, Long id) {}
    public record Download(AttachmentResponse metadata, byte[] content) {}
}
