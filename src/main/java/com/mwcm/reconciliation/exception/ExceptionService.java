package com.mwcm.reconciliation.exception;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mwcm.reconciliation.institution.InstitutionNotFoundException;
import com.mwcm.reconciliation.institution.InstitutionRepository;
import com.mwcm.reconciliation.run.ReconciliationOutcome;
import com.mwcm.reconciliation.run.ReconciliationResult;
import com.mwcm.reconciliation.run.ReconciliationRun;

@Service
@Transactional
public class ExceptionService {
    private final ReconciliationExceptionRepository exceptions;
    private final InstitutionRepository institutions;

    public ExceptionService(
            ReconciliationExceptionRepository exceptions,
            InstitutionRepository institutions) {
        this.exceptions = exceptions;
        this.institutions = institutions;
    }

    public void openFor(ReconciliationRun run, List<ReconciliationResult> results) {
        for (ReconciliationResult result : results) {
            if (result.getOutcome() == ReconciliationOutcome.MATCHED) {
                continue;
            }
            exceptions.save(new ReconciliationException(run, result));
        }
    }

    public List<ReconciliationExceptionResponse> list(
            UUID institutionId,
            ExceptionStatus status,
            ExceptionType type) {
        if (!institutions.existsById(institutionId)) {
            throw new InstitutionNotFoundException(institutionId);
        }
        List<ReconciliationExceptionResponse> responses = new ArrayList<>();
        for (ReconciliationException exception : exceptions.findForInstitution(institutionId, status, type)) {
            responses.add(toResponse(exception));
        }
        return responses;
    }

    public ReconciliationExceptionResponse getById(UUID id) {
        return toResponse(find(id));
    }

    public ReconciliationExceptionResponse updateStatus(UUID id, ExceptionStatus status) {
        ReconciliationException exception = find(id);
        exception.changeStatus(status);
        return toResponse(exceptions.save(exception));
    }

    private ReconciliationException find(UUID id) {
        return exceptions.findById(id)
                .orElseThrow(() -> new ReconciliationExceptionNotFoundException(id));
    }

    private ReconciliationExceptionResponse toResponse(ReconciliationException exception) {
        List<ExceptionStatusChangeResponse> history = new ArrayList<>();
        for (ExceptionStatusChange change : exception.getHistory()) {
            history.add(new ExceptionStatusChangeResponse(change.getStatus(), change.getChangedAt()));
        }
        return new ReconciliationExceptionResponse(
                exception.getId(),
                exception.getInstitution().getId(),
                exception.getRun().getId(),
                exception.getResult().getId(),
                exception.getType(),
                exception.getDescription(),
                exception.getStatus(),
                exception.getCreatedAt(),
                exception.getUpdatedAt(),
                List.copyOf(exception.getTransactionIds()),
                history);
    }
}
