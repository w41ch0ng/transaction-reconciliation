package com.mwcm.reconciliation.run;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
public class ReconciliationController {
    private final ReconciliationService service;

    public ReconciliationController(ReconciliationService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/institutions/{institutionId}/reconciliation-runs")
    public ResponseEntity<ReconciliationRunResponse> create(
            @PathVariable UUID institutionId,
            @Valid @RequestBody CreateReconciliationRunRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(institutionId, request));
    }

    @GetMapping("/api/v1/reconciliation-runs/{id}")
    public ReconciliationRunResponse getById(@PathVariable UUID id) {
        return service.getById(id);
    }
}
