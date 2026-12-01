package com.mwcm.reconciliation.exception;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mwcm.reconciliation.institution.Institution;
import com.mwcm.reconciliation.run.ReconciliationResult;
import com.mwcm.reconciliation.run.ReconciliationRun;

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
@Table(name = "reconciliation_exceptions")
public class ReconciliationException {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "institution_id", nullable = false)
    private Institution institution;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reconciliation_run_id", nullable = false)
    private ReconciliationRun run;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reconciliation_result_id", nullable = false, unique = true)
    private ReconciliationResult result;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 32, nullable = false)
    private ExceptionType type;

    @Column(name = "description", length = 512, nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private ExceptionStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ElementCollection
    @CollectionTable(
            name = "reconciliation_exception_transactions",
            joinColumns = @JoinColumn(name = "reconciliation_exception_id"))
    @OrderColumn(name = "position")
    @Column(name = "transaction_id", nullable = false)
    private List<UUID> transactionIds = new ArrayList<>();

    @ElementCollection
    @CollectionTable(
            name = "exception_status_changes",
            joinColumns = @JoinColumn(name = "reconciliation_exception_id"))
    @OrderColumn(name = "position")
    private List<ExceptionStatusChange> history = new ArrayList<>();

    protected ReconciliationException() {}

    public ReconciliationException(ReconciliationRun run, ReconciliationResult result) {
        if (run == null || result == null || result.getRun() != run) {
            throw new IllegalArgumentException("result must belong to the reconciliation run");
        }
        if (result.getExplanation() == null || result.getExplanation().isBlank()) {
            throw new IllegalArgumentException("description is required");
        }
        if (result.getExplanation().length() > 512) {
            throw new IllegalArgumentException("description must be at most 512 characters");
        }
        if (result.getTransactionIds() == null || result.getTransactionIds().isEmpty()) {
            throw new IllegalArgumentException("at least one transaction is required");
        }

        Instant now = Instant.now();
        this.institution = run.getInstitution();
        this.run = run;
        this.result = result;
        this.type = ExceptionType.from(result.getOutcome());
        this.description = result.getExplanation();
        this.status = ExceptionStatus.OPEN;
        this.createdAt = now;
        this.updatedAt = now;
        this.transactionIds = new ArrayList<>(result.getTransactionIds());
        this.history = new ArrayList<>();
        this.history.add(new ExceptionStatusChange(ExceptionStatus.OPEN, now));
    }

    public void changeStatus(ExceptionStatus next) {
        if (next == null) {
            throw new IllegalArgumentException("status is required");
        }
        if (next == status) {
            throw new IllegalArgumentException("exception status is already " + status);
        }
        if (!allowed(status, next)) {
            throw new IllegalArgumentException("exception status cannot change from " + status + " to " + next);
        }
        Instant now = Instant.now();
        this.status = next;
        this.updatedAt = now;
        this.history.add(new ExceptionStatusChange(next, now));
    }

    public UUID getId() {
        return id;
    }

    public Institution getInstitution() {
        return institution;
    }

    public ReconciliationRun getRun() {
        return run;
    }

    public ReconciliationResult getResult() {
        return result;
    }

    public ExceptionType getType() {
        return type;
    }

    public String getDescription() {
        return description;
    }

    public ExceptionStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<UUID> getTransactionIds() {
        return transactionIds;
    }

    public List<ExceptionStatusChange> getHistory() {
        return history;
    }

    private static boolean allowed(ExceptionStatus current, ExceptionStatus next) {
        return switch (current) {
            case OPEN -> next == ExceptionStatus.UNDER_INVESTIGATION || next == ExceptionStatus.RESOLVED;
            case UNDER_INVESTIGATION -> next == ExceptionStatus.RESOLVED;
            case RESOLVED -> false;
        };
    }
}
