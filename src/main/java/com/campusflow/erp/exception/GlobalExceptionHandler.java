package com.campusflow.erp.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.LocalDateTime;
import java.util.Map;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public Object handleNotFound(ResourceNotFoundException ex, HttpServletRequest request, Model model) {
        if (isApiRequest(request)) {
            return buildJsonError(HttpStatus.NOT_FOUND, ex.getMessage());
        }
        model.addAttribute("statusCode", 404);
        model.addAttribute("errorTitle", "Resource Not Found");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error/error";
    }

    @ExceptionHandler({BusinessValidationException.class, ConflictException.class})
    public Object handleBadRequest(RuntimeException ex, HttpServletRequest request, Model model) {
        HttpStatus status = ex instanceof ConflictException ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
        if (isApiRequest(request)) {
            return buildJsonError(status, ex.getMessage());
        }
        model.addAttribute("statusCode", status.value());
        model.addAttribute("errorTitle", ex instanceof ConflictException ? "Schedule / Data Conflict" : "Validation Error");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error/error";
    }

    @ExceptionHandler({UnauthorizedActionException.class, AccessDeniedException.class})
    public Object handleForbidden(RuntimeException ex, HttpServletRequest request, Model model) {
        if (isApiRequest(request)) {
            return buildJsonError(HttpStatus.FORBIDDEN, ex.getMessage());
        }
        model.addAttribute("statusCode", 403);
        model.addAttribute("errorTitle", "Access Denied");
        model.addAttribute("errorMessage", ex.getMessage() != null ? ex.getMessage() : "You do not have permission to access this resource.");
        return "error/access-denied";
    }

    @ExceptionHandler({FileStorageException.class, MaxUploadSizeExceededException.class})
    public Object handleFileError(Exception ex, HttpServletRequest request, Model model) {
        String msg = ex instanceof MaxUploadSizeExceededException
                ? "Uploaded file exceeds the maximum allowed size of 15 MB."
                : ex.getMessage();
        if (isApiRequest(request)) {
            return buildJsonError(HttpStatus.BAD_REQUEST, msg);
        }
        model.addAttribute("statusCode", 400);
        model.addAttribute("errorTitle", "File Upload Error");
        model.addAttribute("errorMessage", msg);
        return "error/error";
    }

    @ExceptionHandler(Exception.class)
    public Object handleGeneric(Exception ex, HttpServletRequest request, Model model) {
        if (isApiRequest(request)) {
            return buildJsonError(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred: " + ex.getMessage());
        }
        model.addAttribute("statusCode", 500);
        model.addAttribute("errorTitle", "Unexpected Server Error");
        model.addAttribute("errorMessage", ex.getMessage() != null ? ex.getMessage() : "Something went wrong while processing your request.");
        return "error/error";
    }

    private boolean isApiRequest(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String accept = request.getHeader("Accept");
        return (uri != null && uri.startsWith("/api/")) ||
                (accept != null && accept.contains("application/json"));
    }

    private ResponseEntity<Map<String, Object>> buildJsonError(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "status", status.value(),
                "error", status.getReasonPhrase(),
                "message", message != null ? message : "Error"
        ));
    }
}
