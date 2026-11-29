package com.mwcm.reconciliation.run;

import java.util.List;
import java.util.UUID;

public record ReconciliationResultDraft(
        ReconciliationOutcome outcome,
        String explanation,
        List<UUID> transactionIds) {}
