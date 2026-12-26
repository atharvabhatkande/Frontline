package com.atharva.frontline.service;

import com.atharva.frontline.exception.InvalidRequestException;
import com.atharva.frontline.exception.PayloadTooLargeException;
import com.atharva.frontline.exception.UnsupportedAttachmentException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Component
@RequiredArgsConstructor
class AttachmentValidation {
    private static final int MAX_BUFFER_BYTES = 16 * 1024 * 1024;
    private static final int MAX_PIXELS = 12_000_000;
    private final MultipartProperties multipart;

    Upload validate(MultipartFile file) {
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank() || name.length() > 150 || !name.equals(name.strip())
                || name.startsWith(".") || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0 || name.indexOf(':') >= 0
                || name.codePoints().anyMatch(cp -> Character.isISOControl(cp) || Character.getType(cp) == Character.FORMAT)) {
            throw new InvalidRequestException("Invalid attachment file name");
        }
        int separator = name.lastIndexOf('.');
        String mime = switch (separator < 0 ? "" : name.substring(separator + 1).toLowerCase(Locale.ROOT)) {
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "txt", "log" -> "text/plain";
            default -> throw new UnsupportedAttachmentException("Supported attachments are PNG, JPEG, TXT and LOG");
        };
        String declared = file.getContentType();
        if (declared != null) {
            String type = declared.split(";", 2)[0].strip();
            if (!type.equalsIgnoreCase(mime) && !type.equalsIgnoreCase("application/octet-stream")) {
                throw new UnsupportedAttachmentException("Attachment media type does not match its extension");
            }
        }

        long configuredLimit = multipart.getMaxFileSize().toBytes();
        int limit = configuredLimit < 0 ? MAX_BUFFER_BYTES : (int) Math.min(configuredLimit, MAX_BUFFER_BYTES);
        if (file.getSize() > limit) {
            throw new PayloadTooLargeException("Attachment exceeds the file size limit");
        }
        byte[] content;
        try (var input = file.getInputStream()) {
            content = input.readNBytes(limit + 1);
        } catch (IOException e) {
            throw new UncheckedIOException("Attachment could not be read", e);
        }
        if (content.length == 0) {
            throw new InvalidRequestException("Attachment cannot be empty");
        }
        if (content.length > limit) {
            throw new PayloadTooLargeException("Attachment exceeds the file size limit");
        }
        if ("text/plain".equals(mime)) {
            validateText(content);
        } else {
            validateImage(content, mime);
        }
        return new Upload(name, mime, content);
    }

    private void validateText(byte[] content) {
        try {
            var text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content));
            if (text.chars().anyMatch(ch -> Character.isISOControl(ch) && ch != '\t' && ch != '\r' && ch != '\n')) {
                throw new UnsupportedAttachmentException("Text attachment contains unsupported control characters");
            }
        } catch (IOException e) {
            throw new UnsupportedAttachmentException("Text attachments must contain valid UTF-8");
        }
    }

    private void validateImage(byte[] content, String mime) {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new UnsupportedAttachmentException("Invalid image attachment");
            }
            var reader = readers.next();
            try {
                if (!mime.equals("image/" + reader.getFormatName().toLowerCase(Locale.ROOT))) {
                    throw new UnsupportedAttachmentException("Image contents do not match their extension");
                }
                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new UnsupportedAttachmentException("Image dimensions exceed the attachment limit");
                }
                reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new UnsupportedAttachmentException("Invalid image attachment");
        }
    }

    record Upload(String fileName, String contentType, byte[] content) {}
}
