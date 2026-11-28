package com.examplebank.bankguard.api;

import com.examplebank.bankguard.config.RequestIds;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class Errors {
    public static void write(ObjectMapper json, HttpServletRequest req, HttpServletResponse res,
                             int status, String code) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.setHeader("Cache-Control", "no-store");
        json.writeValue(res.getOutputStream(), new Contracts.Error(RequestIds.get(req), code));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Contracts.Error> handle(Exception failure, HttpServletRequest request) {
        int status = failure instanceof ErrorResponse e ? e.getStatusCode().value() : 503;
        if (failure instanceof HttpMessageNotReadableException || failure instanceof MethodArgumentTypeMismatchException)
            status = 400;
        if (failure instanceof AuthenticationException) status = 401;
        String code = switch (status) {
            case 400, 405, 415 -> "INVALID_REQUEST";
            case 401 -> "UNAUTHENTICATED";
            case 422 -> "POLICY_BLOCKED";
            case 403 -> "FORBIDDEN";
            case 404 -> "NOT_FOUND";
            case 409 -> "ALREADY_OVERRIDDEN";
            case 413 -> "MESSAGE_TOO_LARGE";
            default -> "SCREENING_UNAVAILABLE";
        };
        return ResponseEntity.status(status).body(new Contracts.Error(RequestIds.get(request), code));
    }
}
