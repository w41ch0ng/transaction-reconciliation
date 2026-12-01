package com.mwcm.reconciliation.run;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "reconciliation_results")
public class ReconciliationResult {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reconciliation_run_id", nullable = false)
    private ReconciliationRun run;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", length = 32, nullable = false)
    private ReconciliationOutcome outcome;

    @Column(name = "explanation", length = 512, nullable = false)
    private String explanation;

    @ElementCollection
    @CollectionTable(
            name = "reconciliation_result_transactions",
            joinColumns = @JoinColumn(name = "reconciliation_result_id"))
    @OrderColumn(name = "position")
    @Column(name = "transaction_id", nullable = false)
    private List<UUID> transactionIds = new ArrayList<>();

    protected ReconciliationResult() {}

    public ReconciliationResult(ReconciliationRun run, ReconciliationResultDraft draft) {
        if (run == null) {
            throw new IllegalArgumentException("reconciliation run is required");
        }
        if (draft == null || draft.outcome() == null) {
            throw new IllegalArgumentException("outcome is required");
        }
        if (draft.explanation() == null || draft.explanation().isBlank()) {
            throw new IllegalArgumentException("explanation is required");
        }
        if (draft.explanation().length() > 512) {
            throw new IllegalArgumentException("explanation must be at most 512 characters");
        }
        if (draft.transactionIds() == null || draft.transactionIds().isEmpty()) {
            throw new IllegalArgumentException("at least one transaction is required");
        }

        this.run = run;
        this.outcome = draft.outcome();
        this.explanation = draft.explanation();
        this.transactionIds = new ArrayList<>(draft.transactionIds());
    }

    public UUID getId() {
        return id;
    }

    public ReconciliationRun getRun() {
        return run;
    }

    public ReconciliationOutcome getOutcome() {
        return outcome;
    }

    public String getExplanation() {
        return explanation;
    }

    public List<UUID> getTransactionIds() {
        return transactionIds;
    }
}
