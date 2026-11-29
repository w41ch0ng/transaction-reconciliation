package com.mwcm.reconciliation.run;

import java.util.List;
import java.util.UUID;

public record ReconciliationResultResponse(
        UUID id,
        ReconciliationOutcome outcome,
        String explanation,
        List<UUID> transactionIds) {}
