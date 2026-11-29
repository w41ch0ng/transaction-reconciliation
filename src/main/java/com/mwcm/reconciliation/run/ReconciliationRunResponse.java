package com.mwcm.reconciliation.run;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReconciliationRunResponse(
        UUID id,
        UUID institutionId,
        UUID ledgerSourceId,
        UUID processorSourceId,
        Instant periodStart,
        Instant periodEnd,
        ReconciliationRunStatus status,
        Instant startedAt,
        Instant completedAt,
        int matchedCount,
        int amountMismatchCount,
        int currencyMismatchCount,
        int missingCounterpartCount,
        int duplicateRecordCount,
        List<ReconciliationResultResponse> results) {}
