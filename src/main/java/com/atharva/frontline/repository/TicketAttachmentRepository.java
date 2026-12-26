package com.atharva.frontline.repository;

import com.atharva.frontline.dto.response.AttachmentResponse;
import com.atharva.frontline.entity.TicketAttachment;
import com.atharva.frontline.security.AccountType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface TicketAttachmentRepository extends JpaRepository<TicketAttachment, UUID> {
    @Query("""
            select new com.atharva.frontline.dto.response.AttachmentResponse(
                a.id, a.messageId, a.fileName, a.contentType, a.sizeBytes, a.createdAt)
            from TicketAttachment a where a.ticketId = :ticketId and (:messageId is null or a.messageId = :messageId)
            """)
    Page<AttachmentResponse> metadata(@Param("ticketId") Long ticketId, @Param("messageId") Long messageId,
                                      Pageable pageable);

    Optional<TicketAttachment> findByIdAndTicketId(UUID id, Long ticketId);

    @Query("select count(a) as fileCount, coalesce(sum(a.sizeBytes), 0) as byteCount from TicketAttachment a where a.ticketId = :ticketId")
    Usage ticketUsage(@Param("ticketId") Long ticketId);

    @Query("""
            select count(a) as fileCount, coalesce(sum(a.sizeBytes), 0) as byteCount
            from TicketAttachment a where a.uploaderType = :type and a.uploaderId = :id
            """)
    Usage accountUsage(@Param("type") AccountType type, @Param("id") Long id);

    interface Usage {
        long getFileCount();
        long getByteCount();
    }
}
