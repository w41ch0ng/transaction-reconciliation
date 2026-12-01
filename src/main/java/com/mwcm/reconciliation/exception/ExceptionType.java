package com.mwcm.reconciliation.exception;

import com.mwcm.reconciliation.run.ReconciliationOutcome;

public enum ExceptionType {
    AMOUNT_MISMATCH,
    CURRENCY_MISMATCH,
    MISSING_COUNTERPART,
    DUPLICATE_RECORD;

    public static ExceptionType from(ReconciliationOutcome outcome) {
        return switch (outcome) {
            case AMOUNT_MISMATCH -> AMOUNT_MISMATCH;
            case CURRENCY_MISMATCH -> CURRENCY_MISMATCH;
            case MISSING_COUNTERPART -> MISSING_COUNTERPART;
            case DUPLICATE_RECORD -> DUPLICATE_RECORD;
            case MATCHED -> throw new IllegalArgumentException("a matched result does not open an exception");
        };
    }
}
