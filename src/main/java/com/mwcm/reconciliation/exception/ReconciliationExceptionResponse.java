package com.mwcm.reconciliation.exception;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReconciliationExceptionResponse(
        UUID id,
        UUID institutionId,
        UUID reconciliationRunId,
        UUID reconciliationResultId,
        ExceptionType type,
        String description,
        ExceptionStatus status,
        Instant createdAt,
        Instant updatedAt,
        List<UUID> transactionIds,
        List<ExceptionStatusChangeResponse> history) {}
