package com.atharva.frontline.entity;

import com.atharva.frontline.security.AccountType;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Table(name = "ticket_attachment")
public class TicketAttachment extends Audit {
    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(name = "message_id")
    private Long messageId;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Enumerated(EnumType.STRING)
    @Column(name = "uploader_type", nullable = false)
    private AccountType uploaderType;

    @Column(name = "uploader_id", nullable = false)
    private Long uploaderId;

    @Column(name = "content", nullable = false, columnDefinition = "bytea")
    private byte[] content;
}
