package com.mwcm.reconciliation.run;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mwcm.reconciliation.institution.Institution;
import com.mwcm.reconciliation.source.IntegrationSource;
import com.mwcm.reconciliation.source.SourceType;
import com.mwcm.reconciliation.transaction.CurrencyCode;
import com.mwcm.reconciliation.transaction.NormalisedStatus;
import com.mwcm.reconciliation.transaction.TransactionRecord;
import com.mwcm.reconciliation.transaction.TransactionType;

class ReconciliationMatcherTest {
    private final ReconciliationMatcher matcher = new ReconciliationMatcher();

    @Test
    void pairsRecordsByExternalReference() {
        IntegrationSource ledger = source("Core ledger", SourceType.INTERNAL_LEDGER);
        IntegrationSource processor = source("Card processor", SourceType.PAYMENT_PROCESSOR);

        List<ReconciliationResultDraft> results = matcher.compare(
                List.of(
                        transaction(ledger, "TXN-1", TransactionType.PAYMENT, 25000, CurrencyCode.GBP),
                        transaction(ledger, "TXN-2", TransactionType.PAYMENT, 25000, CurrencyCode.GBP),
                        transaction(ledger, "TXN-3", TransactionType.PAYMENT, 3000, CurrencyCode.GBP),
                        transaction(ledger, "TXN-4", TransactionType.PAYMENT, 1000, CurrencyCode.GBP),
                        transaction(ledger, "TXN-6", TransactionType.PAYMENT, 500, CurrencyCode.GBP),
                        transaction(ledger, "TXN-6", TransactionType.PAYMENT, 500, CurrencyCode.GBP)),
                List.of(
                        transaction(processor, "TXN-1", TransactionType.PAYMENT, 25000, CurrencyCode.GBP),
                        transaction(processor, "TXN-2", TransactionType.PAYMENT, 26000, CurrencyCode.GBP),
                        transaction(processor, "TXN-3", TransactionType.PAYMENT, 3000, CurrencyCode.USD),
                        transaction(processor, "TXN-5", TransactionType.REFUND, 800, CurrencyCode.EUR)));

        assertEquals(6, results.size());
        assertEquals(ReconciliationOutcome.MATCHED, results.get(0).outcome());
        assertEquals("TXN-1 records match", results.get(0).explanation());
        assertEquals(ReconciliationOutcome.AMOUNT_MISMATCH, results.get(1).outcome());
        assertEquals("TXN-2 amounts differ: 25000 and 26000", results.get(1).explanation());
        assertEquals(ReconciliationOutcome.CURRENCY_MISMATCH, results.get(2).outcome());
        assertEquals("TXN-3 currencies differ: GBP and USD", results.get(2).explanation());
        assertEquals(ReconciliationOutcome.MISSING_COUNTERPART, results.get(3).outcome());
        assertEquals("TXN-4 has no payment processor record", results.get(3).explanation());
        assertEquals(ReconciliationOutcome.MISSING_COUNTERPART, results.get(4).outcome());
        assertEquals("TXN-5 has no internal ledger record", results.get(4).explanation());
        assertEquals(ReconciliationOutcome.DUPLICATE_RECORD, results.get(5).outcome());
        assertEquals(
                "TXN-6 appears 2 times on the internal ledger and 0 times on the payment processor",
                results.get(5).explanation());
    }

    private IntegrationSource source(String name, SourceType type) {
        Institution institution = new Institution("Northstar Bank", "MATCH-BANK");
        return new IntegrationSource(name, type, institution);
    }

    private TransactionRecord transaction(
            IntegrationSource source,
            String reference,
            TransactionType type,
            long amount,
            CurrencyCode currency) {
        return new TransactionRecord(
                source,
                reference,
                reference,
                type,
                amount,
                currency,
                Instant.parse("2026-11-13T10:30:00Z"),
                "COMPLETED",
                NormalisedStatus.COMPLETED,
                null);
    }
}
