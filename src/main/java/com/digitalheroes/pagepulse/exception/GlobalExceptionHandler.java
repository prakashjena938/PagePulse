package com.digitalheroes.pagepulse.exception;

import com.digitalheroes.pagepulse.dto.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(InvalidUrlException.class)
    public ResponseEntity<ErrorResponse> handleInvalidUrl(InvalidUrlException e) {
        return ResponseEntity.badRequest()
                .body(new ErrorResponse("INVALID_URL", e.getMessage()));
    }

    @ExceptionHandler(UnsupportedContentTypeException.class)
    public ResponseEntity<ErrorResponse> handleUnsupportedContentType(UnsupportedContentTypeException e) {
        return ResponseEntity.unprocessableEntity()
                .body(new ErrorResponse("UNSUPPORTED_CONTENT_TYPE", e.getMessage()));
    }

    @ExceptionHandler(PageFetchException.class)
    public ResponseEntity<ErrorResponse> handlePageFetch(PageFetchException e) {
        // 502 Bad Gateway: we (the server) successfully received the request,
        // but failed while acting as a client to the *target* site.
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(new ErrorResponse("FETCH_FAILED", e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().isEmpty()
                ? "Invalid request body"
                : e.getBindingResult().getFieldErrors().get(0).getDefaultMessage();
        return ResponseEntity.badRequest()
                .body(new ErrorResponse("VALIDATION_ERROR", message));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        // Last-resort safety net so the client always gets JSON, never a raw stack trace.
        return ResponseEntity.internalServerError()
                .body(new ErrorResponse("INTERNAL_ERROR", "Something went wrong while processing the request."));
    }
}
