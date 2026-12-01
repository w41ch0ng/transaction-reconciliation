package com.mwcm.reconciliation.exception;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public class ExceptionStatusChange {
    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 32, nullable = false)
    private ExceptionStatus status;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected ExceptionStatusChange() {}

    public ExceptionStatusChange(ExceptionStatus status, Instant changedAt) {
        this.status = status;
        this.changedAt = changedAt;
    }

    public ExceptionStatus getStatus() {
        return status;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
