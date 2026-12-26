package com.skillconnect.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ErrorDetail(String code, String message, Map<String, String> fields) {
    }

    public record ErrorEnvelope(ErrorDetail error, String requestId) {
    }

    private String requestId(HttpServletRequest req) {
        Object attr = req.getAttribute(RequestCorrelationFilter.REQUEST_ID_ATTR);
        return attr != null ? attr.toString() : UUID.randomUUID().toString();
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorEnvelope> handleApi(ApiException ex, HttpServletRequest req) {
        String rid = requestId(req);
        if (ex.getStatus().is5xxServerError()) {
            log.error("requestId={} code={} message={}", rid, ex.getCode(), ex.getMessage());
        }
        return ResponseEntity.status(ex.getStatus())
            .body(new ErrorEnvelope(new ErrorDetail(ex.getCode(), ex.getMessage(), ex.getFields()), rid));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorEnvelope> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            fields.putIfAbsent(fe.getField(), fe.getDefaultMessage() != null ? fe.getDefaultMessage() : "Invalid value.");
        }
        String firstMsg = fields.values().stream().findFirst().orElse("Validation failed.");
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(new ErrorEnvelope(new ErrorDetail("VALIDATION", firstMsg, fields), requestId(req)));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorEnvelope> handleConstraint(ConstraintViolationException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(new ErrorEnvelope(new ErrorDetail("VALIDATION", ex.getMessage(), null), requestId(req)));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorEnvelope> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(new ErrorEnvelope(new ErrorDetail("VALIDATION", "Invalid parameter: " + ex.getName(), null), requestId(req)));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorEnvelope> handleBadJson(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorEnvelope(new ErrorDetail("INVALID_JSON", "Invalid JSON payload.", null), requestId(req)));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorEnvelope> handleTooLarge(MaxUploadSizeExceededException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
            .body(new ErrorEnvelope(new ErrorDetail("FILE_TOO_LARGE", "The uploaded file is too large.", null), requestId(req)));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorEnvelope> handleIntegrity(DataIntegrityViolationException ex, HttpServletRequest req) {
        String msg = ex.getMostSpecificCause().getMessage();
        if (msg != null && (msg.contains("duplicate key") || msg.contains("unique constraint"))) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorEnvelope(new ErrorDetail("DUPLICATE", "This record already exists.", null), requestId(req)));
        }
        log.error("requestId={} integrityError={}", requestId(req), msg);
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorEnvelope(new ErrorDetail("CONFLICT", "Database constraint violation.", null), requestId(req)));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorEnvelope> handleNotFound(NoResourceFoundException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorEnvelope(new ErrorDetail("NOT_FOUND", "Resource not found.", null), requestId(req)));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorEnvelope> handleFallback(Exception ex, HttpServletRequest req) {
        String rid = requestId(req);
        log.error("requestId={} unhandled={}", rid, ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ErrorEnvelope(new ErrorDetail("INTERNAL", "Unable to process the request.", null), rid));
    }
}
