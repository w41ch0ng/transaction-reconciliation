package com.mwcm.reconciliation.run;

public enum ReconciliationOutcome {
    MATCHED,
    AMOUNT_MISMATCH,
    CURRENCY_MISMATCH,
    MISSING_COUNTERPART,
    DUPLICATE_RECORD
}
