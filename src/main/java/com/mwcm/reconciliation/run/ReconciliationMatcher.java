package com.mwcm.reconciliation.run;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mwcm.reconciliation.transaction.TransactionRecord;

@Component
public class ReconciliationMatcher {
    public List<ReconciliationResultDraft> compare(
            List<TransactionRecord> ledgerRecords,
            List<TransactionRecord> processorRecords) {
        Map<String, List<TransactionRecord>> ledger = group(ledgerRecords);
        Map<String, List<TransactionRecord>> processor = group(processorRecords);
        TreeSet<String> references = new TreeSet<>();
        references.addAll(ledger.keySet());
        references.addAll(processor.keySet());

        List<ReconciliationResultDraft> results = new ArrayList<>();
        for (String reference : references) {
            List<TransactionRecord> left = ledger.getOrDefault(reference, List.of());
            List<TransactionRecord> right = processor.getOrDefault(reference, List.of());
            if (left.size() > 1 || right.size() > 1) {
                results.add(duplicate(reference, left, right));
            } else if (left.isEmpty()) {
                results.add(missing(reference, "internal ledger", right));
            } else if (right.isEmpty()) {
                results.add(missing(reference, "payment processor", left));
            } else {
                results.add(comparePair(reference, left.get(0), right.get(0)));
            }
        }
        return results;
    }

    private ReconciliationResultDraft comparePair(
            String reference,
            TransactionRecord ledger,
            TransactionRecord processor) {
        if (ledger.getCurrency() != processor.getCurrency()) {
            return draft(
                    ReconciliationOutcome.CURRENCY_MISMATCH,
                    reference + " currencies differ: " + ledger.getCurrency() + " and " + processor.getCurrency(),
                    List.of(ledger, processor));
        }
        if (ledger.getAmountMinorUnits() != processor.getAmountMinorUnits()) {
            return draft(
                    ReconciliationOutcome.AMOUNT_MISMATCH,
                    reference + " amounts differ: " + ledger.getAmountMinorUnits()
                            + " and " + processor.getAmountMinorUnits(),
                    List.of(ledger, processor));
        }
        return draft(ReconciliationOutcome.MATCHED, reference + " records match", List.of(ledger, processor));
    }

    private ReconciliationResultDraft duplicate(
            String reference,
            List<TransactionRecord> ledger,
            List<TransactionRecord> processor) {
        List<TransactionRecord> involved = new ArrayList<>();
        involved.addAll(ledger);
        involved.addAll(processor);
        String explanation = reference + " appears " + times(ledger.size())
                + " on the internal ledger and " + times(processor.size())
                + " on the payment processor";
        return draft(ReconciliationOutcome.DUPLICATE_RECORD, explanation, involved);
    }

    private ReconciliationResultDraft missing(
            String reference,
            String missingSide,
            List<TransactionRecord> present) {
        return draft(
                ReconciliationOutcome.MISSING_COUNTERPART,
                reference + " has no " + missingSide + " record",
                present);
    }

    private ReconciliationResultDraft draft(
            ReconciliationOutcome outcome,
            String explanation,
            List<TransactionRecord> records) {
        List<UUID> transactionIds = new ArrayList<>();
        for (TransactionRecord record : records) {
            if (record.getId() != null) {
                transactionIds.add(record.getId());
            }
        }
        transactionIds.sort(UUID::compareTo);
        return new ReconciliationResultDraft(outcome, explanation, transactionIds);
    }

    private Map<String, List<TransactionRecord>> group(List<TransactionRecord> records) {
        Map<String, List<TransactionRecord>> grouped = new TreeMap<>();
        for (TransactionRecord record : records) {
            grouped.computeIfAbsent(record.getExternalReference(), key -> new ArrayList<>()).add(record);
        }
        return grouped;
    }

    private String times(int count) {
        return count + (count == 1 ? " time" : " times");
    }
}
