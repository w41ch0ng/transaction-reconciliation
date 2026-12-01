package com.mwcm.reconciliation.exception;

import java.util.UUID;

public class ReconciliationExceptionNotFoundException extends RuntimeException {
    public ReconciliationExceptionNotFoundException(UUID id) {
        super("reconciliation exception not found: " + id);
    }
}
