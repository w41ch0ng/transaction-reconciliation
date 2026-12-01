package com.mwcm.reconciliation.exception;

import java.time.Instant;

public record ExceptionStatusChangeResponse(ExceptionStatus status, Instant changedAt) {}
