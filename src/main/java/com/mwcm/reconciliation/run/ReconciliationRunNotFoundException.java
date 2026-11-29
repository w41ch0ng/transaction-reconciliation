package com.mwcm.reconciliation.run;

import java.util.UUID;

public class ReconciliationRunNotFoundException extends RuntimeException {
    public ReconciliationRunNotFoundException(UUID id) {
        super("reconciliation run not found: " + id);
    }
}
