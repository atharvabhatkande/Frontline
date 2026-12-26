package com.atharva.frontline.controller;

import com.atharva.frontline.dto.response.ApplicationResponse;
import com.atharva.frontline.dto.response.AttachmentResponse;
import com.atharva.frontline.dto.response.PageResponse;
import com.atharva.frontline.service.TicketAttachmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/attachments")
@Tag(name = "Private ticket attachments")
@SecurityRequirement(name = "bearerAuth")
public class TicketAttachmentController {
    private final TicketAttachmentService attachments;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload a private ticket attachment",
            description = "Send one file part. Supply messageId to attach it to your own message on the same ticket.")
    public ApplicationResponse<AttachmentResponse> upload(@RequestParam String ticketNo,
            @RequestParam(required = false) Long messageId, @RequestPart("file") MultipartFile file,
            @AuthenticationPrincipal UserDetails actor) {
        return new ApplicationResponse<>(attachments.upload(ticketNo, messageId, file, actor));
    }

    @GetMapping
    @Operation(summary = "List attachment metadata for an authorized ticket or message")
    public ApplicationResponse<PageResponse<AttachmentResponse>> list(@RequestParam String ticketNo,
            @RequestParam(required = false) Long messageId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @AuthenticationPrincipal UserDetails actor) {
        return new ApplicationResponse<>(attachments.list(ticketNo, messageId, page, size, actor));
    }

    @GetMapping("/{id}/download")
    @Operation(summary = "Download an attachment after authorizing its ticket")
    @ApiResponse(responseCode = "200", description = "Private file bytes", content = @Content(
            mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE, schema = @Schema(type = "string", format = "binary")))
    public ResponseEntity<byte[]> download(@PathVariable UUID id, @RequestParam String ticketNo,
            @AuthenticationPrincipal UserDetails actor) {
        var download = attachments.download(ticketNo, id, actor);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(download.metadata().sizeBytes())
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(download.metadata().fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(download.content());
    }
}
