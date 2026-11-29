CREATE TABLE reconciliation_runs (
    id UUID PRIMARY KEY,
    institution_id UUID NOT NULL REFERENCES institutions (id),
    ledger_source_id UUID NOT NULL REFERENCES integration_sources (id),
    processor_source_id UUID NOT NULL REFERENCES integration_sources (id),
    period_start TIMESTAMPTZ NOT NULL,
    period_end TIMESTAMPTZ NOT NULL,
    status VARCHAR(32) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL,
    matched_count INTEGER NOT NULL,
    amount_mismatch_count INTEGER NOT NULL,
    currency_mismatch_count INTEGER NOT NULL,
    missing_counterpart_count INTEGER NOT NULL,
    duplicate_record_count INTEGER NOT NULL,
    CONSTRAINT reconciliation_runs_status_check
        CHECK (status IN ('RUNNING', 'COMPLETED')),
    CONSTRAINT reconciliation_runs_period_check
        CHECK (period_end > period_start),
    CONSTRAINT reconciliation_runs_matched_count_check
        CHECK (matched_count >= 0),
    CONSTRAINT reconciliation_runs_amount_mismatch_count_check
        CHECK (amount_mismatch_count >= 0),
    CONSTRAINT reconciliation_runs_currency_mismatch_count_check
        CHECK (currency_mismatch_count >= 0),
    CONSTRAINT reconciliation_runs_missing_counterpart_count_check
        CHECK (missing_counterpart_count >= 0),
    CONSTRAINT reconciliation_runs_duplicate_record_count_check
        CHECK (duplicate_record_count >= 0)
);

CREATE INDEX reconciliation_runs_institution_id_idx
    ON reconciliation_runs (institution_id);
CREATE INDEX reconciliation_runs_ledger_source_id_idx
    ON reconciliation_runs (ledger_source_id);
CREATE INDEX reconciliation_runs_processor_source_id_idx
    ON reconciliation_runs (processor_source_id);

CREATE TABLE reconciliation_results (
    id UUID PRIMARY KEY,
    reconciliation_run_id UUID NOT NULL REFERENCES reconciliation_runs (id),
    outcome VARCHAR(32) NOT NULL,
    explanation VARCHAR(512) NOT NULL,
    CONSTRAINT reconciliation_results_outcome_check
        CHECK (outcome IN (
            'MATCHED',
            'AMOUNT_MISMATCH',
            'CURRENCY_MISMATCH',
            'MISSING_COUNTERPART',
            'DUPLICATE_RECORD'
        ))
);

CREATE INDEX reconciliation_results_run_id_idx
    ON reconciliation_results (reconciliation_run_id);

CREATE TABLE reconciliation_result_transactions (
    reconciliation_result_id UUID NOT NULL REFERENCES reconciliation_results (id),
    transaction_id UUID NOT NULL REFERENCES transactions (id),
    position INTEGER NOT NULL,
    PRIMARY KEY (reconciliation_result_id, position)
);

CREATE INDEX reconciliation_result_transactions_transaction_id_idx
    ON reconciliation_result_transactions (transaction_id);
