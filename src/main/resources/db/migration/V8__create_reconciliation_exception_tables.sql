CREATE TABLE reconciliation_exceptions (
    id UUID PRIMARY KEY,
    institution_id UUID NOT NULL REFERENCES institutions (id),
    reconciliation_run_id UUID NOT NULL REFERENCES reconciliation_runs (id),
    reconciliation_result_id UUID NOT NULL REFERENCES reconciliation_results (id),
    type VARCHAR(32) NOT NULL,
    description VARCHAR(512) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT reconciliation_exceptions_result_id_key UNIQUE (reconciliation_result_id),
    CONSTRAINT reconciliation_exceptions_type_check
        CHECK (type IN (
            'AMOUNT_MISMATCH',
            'CURRENCY_MISMATCH',
            'MISSING_COUNTERPART',
            'DUPLICATE_RECORD'
        )),
    CONSTRAINT reconciliation_exceptions_status_check
        CHECK (status IN ('OPEN', 'UNDER_INVESTIGATION', 'RESOLVED'))
);

CREATE INDEX reconciliation_exceptions_institution_id_idx
    ON reconciliation_exceptions (institution_id);
CREATE INDEX reconciliation_exceptions_run_id_idx
    ON reconciliation_exceptions (reconciliation_run_id);

CREATE TABLE reconciliation_exception_transactions (
    reconciliation_exception_id UUID NOT NULL REFERENCES reconciliation_exceptions (id),
    transaction_id UUID NOT NULL REFERENCES transactions (id),
    position INTEGER NOT NULL,
    PRIMARY KEY (reconciliation_exception_id, position)
);

CREATE INDEX reconciliation_exception_transactions_transaction_id_idx
    ON reconciliation_exception_transactions (transaction_id);

CREATE TABLE exception_status_changes (
    reconciliation_exception_id UUID NOT NULL REFERENCES reconciliation_exceptions (id),
    position INTEGER NOT NULL,
    status VARCHAR(32) NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (reconciliation_exception_id, position),
    CONSTRAINT exception_status_changes_status_check
        CHECK (status IN ('OPEN', 'UNDER_INVESTIGATION', 'RESOLVED'))
);
