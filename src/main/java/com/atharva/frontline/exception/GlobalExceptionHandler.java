package com.atharva.frontline.exception;

import com.atharva.frontline.dto.response.ApplicationResponse;
import com.atharva.frontline.dto.response.ErrorResponse;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

@ControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(org.springframework.mail.MailException.class)
    public ResponseEntity<ApplicationResponse<Void>> mailUnavailable() {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "Email delivery is unavailable. Check the mail configuration and try again.");
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApplicationResponse<Void>> notFound(NotFoundException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler({AlreadyExistException.class, TicketConflictException.class})
    public ResponseEntity<ApplicationResponse<Void>> conflict(RuntimeException e) {
        return error(HttpStatus.CONFLICT, e.getMessage());
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ApplicationResponse<Void>> concurrentWrite() {
        return error(HttpStatus.CONFLICT, "Ticket is being updated. Reload and retry.");
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApplicationResponse<Void>> unauthorized(AuthenticationException e) {
        return error(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler({ForbiddenException.class, AuthorizationException.class})
    public ResponseEntity<ApplicationResponse<Void>> forbidden(RuntimeException e) {
        return error(HttpStatus.FORBIDDEN, e.getMessage());
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ApplicationResponse<Void>> invalidRequest(InvalidRequestException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class, MissingServletRequestPartException.class, MultipartException.class})
    public ResponseEntity<ApplicationResponse<Void>> badRequest() {
        return error(HttpStatus.BAD_REQUEST, "Invalid request");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApplicationResponse<Void>> oversizedMultipart() {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, "Upload exceeds the request size limit");
    }

    @ExceptionHandler(PayloadTooLargeException.class)
    public ResponseEntity<ApplicationResponse<Void>> oversizedAttachment(PayloadTooLargeException e) {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, e.getMessage());
    }

    @ExceptionHandler(UnsupportedAttachmentException.class)
    public ResponseEntity<ApplicationResponse<Void>> unsupportedAttachment(UnsupportedAttachmentException e) {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, e.getMessage());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApplicationResponse<Void>> unsupportedRequestType() {
        return error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported request media type");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApplicationResponse<Void>> validation(MethodArgumentNotValidException e) {
        List<ErrorResponse> errors = e.getBindingResult().getFieldErrors().stream()
                .map(field -> new ErrorResponse(field.getDefaultMessage(), Instant.now(), 400, field.getField()))
                .toList();
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(new ApplicationResponse<Void>(errors));
    }

    @ExceptionHandler({SQLException.class, RuntimeException.class})
    public ResponseEntity<ApplicationResponse<Void>> internalError() {
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "An internal error occurred");
    }

    private ResponseEntity<ApplicationResponse<Void>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(new ApplicationResponse<Void>(
                List.of(new ErrorResponse(message, status.value()))));
    }
}
