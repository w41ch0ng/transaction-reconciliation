package com.mwcm.reconciliation.exception;

import jakarta.validation.constraints.NotNull;

public record UpdateExceptionStatusRequest(@NotNull ExceptionStatus status) {}
