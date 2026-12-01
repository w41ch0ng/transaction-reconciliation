package com.mwcm.reconciliation.exception;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
public class ExceptionController {
    private final ExceptionService service;

    public ExceptionController(ExceptionService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/institutions/{institutionId}/exceptions")
    public List<ReconciliationExceptionResponse> list(
            @PathVariable UUID institutionId,
            @RequestParam(required = false) ExceptionStatus status,
            @RequestParam(required = false) ExceptionType type) {
        return service.list(institutionId, status, type);
    }

    @GetMapping("/api/v1/exceptions/{id}")
    public ReconciliationExceptionResponse getById(@PathVariable UUID id) {
        return service.getById(id);
    }

    @PatchMapping("/api/v1/exceptions/{id}")
    public ReconciliationExceptionResponse updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateExceptionStatusRequest request) {
        return service.updateStatus(id, request.status());
    }
}
