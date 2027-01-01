package com.smartworkforce;

import com.smartworkforce.Models.*;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/** Shared helpers: current user, audit log and error messages. */
public final class Support {
    private Support() {}

    public static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    @Component
    public static class CurrentUser {
        private final Repos.Users users;

        CurrentUser(Repos.Users users) {
            this.users = users;
        }

        public AppUser get() {
            String name = SecurityContextHolder.getContext().getAuthentication().getName();
            return users.findByUsername(name)
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED, "Unknown user"));
        }

        public Employee employee() {
            Employee e = get().employee;
            if (e == null) throw error(HttpStatus.BAD_REQUEST, "This account has no employee record");
            return e;
        }
    }

    @Component
    public static class Audit {
        private final Repos.Audits audits;
        private final CurrentUser current;

        Audit(Repos.Audits audits, CurrentUser current) {
            this.audits = audits;
            this.current = current;
        }

        public void log(String action, String details) {
            AuditLog entry = new AuditLog();
            entry.actor = current.get().username;
            entry.action = action;
            entry.details = details;
            audits.save(entry);
        }
    }

    @RestControllerAdvice
    public static class Errors {
        @ExceptionHandler(ResponseStatusException.class)
        ResponseEntity<Map<String, String>> status(ResponseStatusException ex) {
            return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error", String.valueOf(ex.getReason())));
        }

        @ExceptionHandler(MethodArgumentNotValidException.class)
        ResponseEntity<Map<String, String>> invalid(MethodArgumentNotValidException ex) {
            var field = ex.getBindingResult().getFieldErrors().get(0);
            return ResponseEntity.badRequest()
                .body(Map.of("error", field.getField() + " " + field.getDefaultMessage()));
        }

        /** The database unique constraints are the last defence against duplicates. */
        @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
        ResponseEntity<Map<String, String>> conflict(Exception ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "Duplicate or conflicting change. Refresh and try again."));
        }
    }
}
