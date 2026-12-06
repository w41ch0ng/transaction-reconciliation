package com.mwcm.reconciliation.run;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
@AutoConfigureMockMvc
@Transactional
class ReconciliationControllerTest {
    private static final String PERIOD_START = "2026-11-01T00:00:00Z";
    private static final String PERIOD_END = "2026-12-01T00:00:00Z";
    private static final String INSIDE = "2026-11-13T10:30:00Z";

    private final MockMvc mockMvc;
    private final Map<String, String> apiKeys = new HashMap<>();

    @Autowired
    ReconciliationControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void runComparesTheTwoSources() throws Exception {
        String institutionId = createInstitution("RECON-BANK");
        String ledgerId = createSource(institutionId, "Core ledger", "INTERNAL_LEDGER");
        String processorId = createSource(institutionId, "Card processor", "PAYMENT_PROCESSOR");

        postTransaction(ledgerId, "match-ledger", transaction("TXN-1", "PAYMENT", 25000, "GBP", INSIDE));
        postTransaction(processorId, "match-processor", transaction("TXN-1", "PAYMENT", 25000, "GBP", INSIDE));
        postTransaction(ledgerId, "amount-ledger", transaction("TXN-2", "PAYMENT", 25000, "GBP", INSIDE));
        postTransaction(processorId, "amount-processor", transaction("TXN-2", "PAYMENT", 26000, "GBP", INSIDE));
        postTransaction(ledgerId, "currency-ledger", transaction("TXN-3", "PAYMENT", 3000, "GBP", INSIDE));
        postTransaction(processorId, "currency-processor", transaction("TXN-3", "PAYMENT", 3000, "USD", INSIDE));
        postTransaction(ledgerId, "missing-ledger", transaction("TXN-4", "PAYMENT", 1000, "GBP", INSIDE));
        postTransaction(processorId, "missing-processor", transaction("TXN-5", "REFUND", 800, "EUR", INSIDE));
        postTransaction(ledgerId, "dup-ledger-1", transaction("TXN-6", "PAYMENT", 500, "GBP", INSIDE));
        postTransaction(ledgerId, "dup-ledger-2", transaction("TXN-6", "PAYMENT", 500, "GBP", INSIDE));
        postTransaction(ledgerId, "outside-ledger", transaction("TXN-OUT", "PAYMENT", 900, "GBP", "2026-10-01T00:00:00Z"));

        String created = mockMvc.perform(post("/api/v1/institutions/" + institutionId + "/reconciliation-runs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(runRequest(ledgerId, processorId)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("COMPLETED"))
            .andExpect(jsonPath("$.matchedCount").value(1))
            .andExpect(jsonPath("$.amountMismatchCount").value(1))
            .andExpect(jsonPath("$.currencyMismatchCount").value(1))
            .andExpect(jsonPath("$.missingCounterpartCount").value(2))
            .andExpect(jsonPath("$.duplicateRecordCount").value(1))
            .andExpect(jsonPath("$.results.length()").value(6))
            .andExpect(jsonPath("$.results[0].outcome").value("MATCHED"))
            .andExpect(jsonPath("$.results[0].explanation").value("TXN-1 records match"))
            .andExpect(jsonPath("$.results[0].transactionIds.length()").value(2))
            .andExpect(jsonPath("$.results[1].outcome").value("AMOUNT_MISMATCH"))
            .andExpect(jsonPath("$.results[2].outcome").value("CURRENCY_MISMATCH"))
            .andExpect(jsonPath("$.results[3].outcome").value("MISSING_COUNTERPART"))
            .andExpect(jsonPath("$.results[4].explanation").value("TXN-5 has no internal ledger record"))
            .andExpect(jsonPath("$.results[5].outcome").value("DUPLICATE_RECORD"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String runId = JsonPath.read(created, "$.id");

        mockMvc.perform(get("/api/v1/reconciliation-runs/" + runId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(runId))
            .andExpect(jsonPath("$.results.length()").value(6));
    }

    @Test
    void missingInstitutionReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/institutions/00000000-0000-0000-0000-000000000000/reconciliation-runs")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "ledgerSourceId": "00000000-0000-0000-0000-000000000001",
                          "processorSourceId": "00000000-0000-0000-0000-000000000002",
                          "periodStart": "2026-11-01T00:00:00Z",
                          "periodEnd": "2026-12-01T00:00:00Z"
                        }
                        """))
            .andExpect(status().isNotFound());
    }

    @Test
    void processorSourceUsedAsTheLedgerReturnsBadRequest() throws Exception {
        String institutionId = createInstitution("RECON-TYPE");
        String processorId = createSource(institutionId, "Card processor", "PAYMENT_PROCESSOR");
        String ledgerId = createSource(institutionId, "Core ledger", "INTERNAL_LEDGER");

        mockMvc.perform(post("/api/v1/institutions/" + institutionId + "/reconciliation-runs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(runRequest(processorId, ledgerId)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("ledger source must be an internal ledger"));
    }

    @Test
    void missingRunReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/reconciliation-runs/00000000-0000-0000-0000-000000000000"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value(
                    "reconciliation run not found: 00000000-0000-0000-0000-000000000000"));
    }

    private String runRequest(String ledgerId, String processorId) {
        return """
                {
                  "ledgerSourceId": "%s",
                  "processorSourceId": "%s",
                  "periodStart": "%s",
                  "periodEnd": "%s"
                }
                """.formatted(ledgerId, processorId, PERIOD_START, PERIOD_END);
    }

    private String transaction(
            String reference,
            String type,
            int amount,
            String currency,
            String timestamp) {
        return """
                {
                  "externalReference": "%s",
                  "transactionType": "%s",
                  "amountMinorUnits": %d,
                  "currency": "%s",
                  "transactionTimestamp": "%s",
                  "status": "COMPLETED"
                }
                """.formatted(reference, type, amount, currency, timestamp);
    }

    private void postTransaction(String sourceId, String idempotencyKey, String body) throws Exception {
        mockMvc.perform(post("/api/v1/sources/" + sourceId + "/transactions")
                .header("X-Api-Key", apiKeys.get(sourceId))
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isAccepted());
    }

    private String createInstitution(String code) throws Exception {
        String response = mockMvc.perform(post("/api/v1/institutions")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Recon Bank\",\"code\":\"" + code + "\"}"))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private String createSource(String institutionId, String name, String sourceType) throws Exception {
        String response = mockMvc.perform(post("/api/v1/institutions/" + institutionId + "/sources")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"sourceType\":\"" + sourceType + "\"}"))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        String sourceId = JsonPath.read(response, "$.id");
        apiKeys.put(sourceId, JsonPath.read(response, "$.apiKey"));
        return sourceId;
    }
}
