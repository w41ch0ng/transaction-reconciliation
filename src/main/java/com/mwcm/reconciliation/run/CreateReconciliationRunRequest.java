package com.mwcm.reconciliation.run;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record CreateReconciliationRunRequest(
        @NotNull UUID ledgerSourceId,
        @NotNull UUID processorSourceId,
        @NotNull Instant periodStart,
        @NotNull Instant periodEnd) {}
