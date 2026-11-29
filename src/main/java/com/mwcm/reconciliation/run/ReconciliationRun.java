package com.mwcm.reconciliation.run;

import java.time.Instant;
import java.util.UUID;

import com.mwcm.reconciliation.institution.Institution;
import com.mwcm.reconciliation.source.IntegrationSource;
import com.mwcm.reconciliation.source.SourceType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "reconciliation_runs")
public class ReconciliationRun {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "institution_id", nullable = false)
    private Institution institution;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ledger_source_id", nullable = false)
    private IntegrationSource ledgerSource;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "processor_source_id", nullable = false)
    private IntegrationSource processorSource;

    @Column(name = "period_start", nullable = false)
    private Instant periodStart;

    @Column(name = "period_end", nullable = false)
    private Instant periodEnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private ReconciliationRunStatus status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "amount_mismatch_count", nullable = false)
    private int amountMismatchCount;

    @Column(name = "currency_mismatch_count", nullable = false)
    private int currencyMismatchCount;

    @Column(name = "missing_counterpart_count", nullable = false)
    private int missingCounterpartCount;

    @Column(name = "duplicate_record_count", nullable = false)
    private int duplicateRecordCount;

    protected ReconciliationRun() {}

    public ReconciliationRun(
            Institution institution,
            IntegrationSource ledgerSource,
            IntegrationSource processorSource,
            Instant periodStart,
            Instant periodEnd) {
        if (institution == null || !institution.isActive()) {
            throw new IllegalArgumentException("institution is required and must be active");
        }
        if (ledgerSource == null || !ledgerSource.isActive()) {
            throw new IllegalArgumentException("ledger source is required and must be active");
        }
        if (processorSource == null || !processorSource.isActive()) {
            throw new IllegalArgumentException("processor source is required and must be active");
        }
        if (!institution.getId().equals(ledgerSource.getInstitution().getId())
                || !institution.getId().equals(processorSource.getInstitution().getId())) {
            throw new IllegalArgumentException("sources must belong to the institution");
        }
        if (ledgerSource.getSourceType() != SourceType.INTERNAL_LEDGER) {
            throw new IllegalArgumentException("ledger source must be an internal ledger");
        }
        if (processorSource.getSourceType() != SourceType.PAYMENT_PROCESSOR) {
            throw new IllegalArgumentException("processor source must be a payment processor");
        }
        if (periodStart == null || periodEnd == null || !periodEnd.isAfter(periodStart)) {
            throw new IllegalArgumentException("period end must be after period start");
        }

        this.institution = institution;
        this.ledgerSource = ledgerSource;
        this.processorSource = processorSource;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.status = ReconciliationRunStatus.RUNNING;
        this.startedAt = Instant.now();
        this.completedAt = this.startedAt;
        this.matchedCount = 0;
        this.amountMismatchCount = 0;
        this.currencyMismatchCount = 0;
        this.missingCounterpartCount = 0;
        this.duplicateRecordCount = 0;
    }

    public void complete(
            int matchedCount,
            int amountMismatchCount,
            int currencyMismatchCount,
            int missingCounterpartCount,
            int duplicateRecordCount) {
        this.status = ReconciliationRunStatus.COMPLETED;
        this.completedAt = Instant.now();
        this.matchedCount = matchedCount;
        this.amountMismatchCount = amountMismatchCount;
        this.currencyMismatchCount = currencyMismatchCount;
        this.missingCounterpartCount = missingCounterpartCount;
        this.duplicateRecordCount = duplicateRecordCount;
    }

    public UUID getId() {
        return id;
    }

    public Institution getInstitution() {
        return institution;
    }

    public IntegrationSource getLedgerSource() {
        return ledgerSource;
    }

    public IntegrationSource getProcessorSource() {
        return processorSource;
    }

    public Instant getPeriodStart() {
        return periodStart;
    }

    public Instant getPeriodEnd() {
        return periodEnd;
    }

    public ReconciliationRunStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public int getMatchedCount() {
        return matchedCount;
    }

    public int getAmountMismatchCount() {
        return amountMismatchCount;
    }

    public int getCurrencyMismatchCount() {
        return currencyMismatchCount;
    }

    public int getMissingCounterpartCount() {
        return missingCounterpartCount;
    }

    public int getDuplicateRecordCount() {
        return duplicateRecordCount;
    }
}
