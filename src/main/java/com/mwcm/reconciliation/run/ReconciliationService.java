package com.mwcm.reconciliation.run;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mwcm.reconciliation.exception.ExceptionService;
import com.mwcm.reconciliation.institution.Institution;
import com.mwcm.reconciliation.institution.InstitutionNotFoundException;
import com.mwcm.reconciliation.institution.InstitutionRepository;
import com.mwcm.reconciliation.source.IntegrationSource;
import com.mwcm.reconciliation.source.IntegrationSourceNotFoundException;
import com.mwcm.reconciliation.source.IntegrationSourceRepository;
import com.mwcm.reconciliation.transaction.TransactionRecord;
import com.mwcm.reconciliation.transaction.TransactionRepository;

@Service
@Transactional
public class ReconciliationService {
    private final ReconciliationRunRepository runs;
    private final ReconciliationResultRepository results;
    private final InstitutionRepository institutions;
    private final IntegrationSourceRepository sources;
    private final TransactionRepository transactions;
    private final ReconciliationMatcher matcher;
    private final ExceptionService exceptions;

    public ReconciliationService(
            ReconciliationRunRepository runs,
            ReconciliationResultRepository results,
            InstitutionRepository institutions,
            IntegrationSourceRepository sources,
            TransactionRepository transactions,
            ReconciliationMatcher matcher,
            ExceptionService exceptions) {
        this.runs = runs;
        this.results = results;
        this.institutions = institutions;
        this.sources = sources;
        this.transactions = transactions;
        this.matcher = matcher;
        this.exceptions = exceptions;
    }

    public ReconciliationRunResponse create(UUID institutionId, CreateReconciliationRunRequest request) {
        Institution institution = institutions.findById(institutionId)
                .orElseThrow(() -> new InstitutionNotFoundException(institutionId));
        IntegrationSource ledger = sources.findById(request.ledgerSourceId())
                .orElseThrow(() -> new IntegrationSourceNotFoundException(request.ledgerSourceId()));
        IntegrationSource processor = sources.findById(request.processorSourceId())
                .orElseThrow(() -> new IntegrationSourceNotFoundException(request.processorSourceId()));

        ReconciliationRun run = new ReconciliationRun(
                institution,
                ledger,
                processor,
                request.periodStart(),
                request.periodEnd());
        List<TransactionRecord> ledgerRecords = transactions.findForPeriod(
                ledger.getId(), request.periodStart(), request.periodEnd());
        List<TransactionRecord> processorRecords = transactions.findForPeriod(
                processor.getId(), request.periodStart(), request.periodEnd());
        List<ReconciliationResultDraft> drafts = matcher.compare(ledgerRecords, processorRecords);
        run.complete(
                count(drafts, ReconciliationOutcome.MATCHED),
                count(drafts, ReconciliationOutcome.AMOUNT_MISMATCH),
                count(drafts, ReconciliationOutcome.CURRENCY_MISMATCH),
                count(drafts, ReconciliationOutcome.MISSING_COUNTERPART),
                count(drafts, ReconciliationOutcome.DUPLICATE_RECORD));

        ReconciliationRun saved = runs.save(run);
        List<ReconciliationResult> stored = new ArrayList<>();
        for (ReconciliationResultDraft draft : drafts) {
            stored.add(results.save(new ReconciliationResult(saved, draft)));
        }
        exceptions.openFor(saved, stored);
        return toResponse(saved, stored);
    }

    public ReconciliationRunResponse getById(UUID id) {
        ReconciliationRun run = runs.findById(id)
                .orElseThrow(() -> new ReconciliationRunNotFoundException(id));
        return toResponse(run, results.findByRunIdOrderByExplanationAsc(id));
    }

    private int count(List<ReconciliationResultDraft> drafts, ReconciliationOutcome outcome) {
        int count = 0;
        for (ReconciliationResultDraft draft : drafts) {
            if (draft.outcome() == outcome) {
                count++;
            }
        }
        return count;
    }

    private ReconciliationRunResponse toResponse(ReconciliationRun run, List<ReconciliationResult> stored) {
        List<ReconciliationResultResponse> resultResponses = new ArrayList<>();
        for (ReconciliationResult result : stored) {
            resultResponses.add(new ReconciliationResultResponse(
                    result.getId(),
                    result.getOutcome(),
                    result.getExplanation(),
                    List.copyOf(result.getTransactionIds())));
        }
        return new ReconciliationRunResponse(
                run.getId(),
                run.getInstitution().getId(),
                run.getLedgerSource().getId(),
                run.getProcessorSource().getId(),
                run.getPeriodStart(),
                run.getPeriodEnd(),
                run.getStatus(),
                run.getStartedAt(),
                run.getCompletedAt(),
                run.getMatchedCount(),
                run.getAmountMismatchCount(),
                run.getCurrencyMismatchCount(),
                run.getMissingCounterpartCount(),
                run.getDuplicateRecordCount(),
                resultResponses);
    }
}
