package com.mwcm.reconciliation.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
class ExceptionControllerTest {
    private static final String PERIOD_START = "2026-11-01T00:00:00Z";
    private static final String PERIOD_END = "2026-12-01T00:00:00Z";
    private static final String INSIDE = "2026-11-13T10:30:00Z";

    private final MockMvc mockMvc;
    private final Map<String, String> apiKeys = new HashMap<>();

    @Autowired
    ExceptionControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void discrepanciesOpenExceptionsAndStatusChangesAreRecorded() throws Exception {
        String institutionId = createInstitution("EXC-BANK");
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

        String created = mockMvc.perform(post("/api/v1/institutions/" + institutionId + "/reconciliation-runs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(runRequest(ledgerId, processorId)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
        String runId = JsonPath.read(created, "$.id");

        String listed = mockMvc.perform(get("/api/v1/institutions/" + institutionId + "/exceptions"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(5))
            .andExpect(jsonPath("$[0].type").value("AMOUNT_MISMATCH"))
            .andExpect(jsonPath("$[0].description").value("TXN-2 amounts differ: 25000 and 26000"))
            .andExpect(jsonPath("$[0].status").value("OPEN"))
            .andExpect(jsonPath("$[0].reconciliationRunId").value(runId))
            .andExpect(jsonPath("$[0].transactionIds.length()").value(2))
            .andExpect(jsonPath("$[0].history.length()").value(1))
            .andExpect(jsonPath("$[0].history[0].status").value("OPEN"))
            .andExpect(jsonPath("$[1].type").value("CURRENCY_MISMATCH"))
            .andExpect(jsonPath("$[1].description").value("TXN-3 currencies differ: GBP and USD"))
            .andExpect(jsonPath("$[2].type").value("MISSING_COUNTERPART"))
            .andExpect(jsonPath("$[2].description").value("TXN-4 has no payment processor record"))
            .andExpect(jsonPath("$[3].description").value("TXN-5 has no internal ledger record"))
            .andExpect(jsonPath("$[4].type").value("DUPLICATE_RECORD"))
            .andExpect(jsonPath("$[4].description").value(
                    "TXN-6 appears 2 times on the internal ledger and 0 times on the payment processor"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String exceptionId = JsonPath.read(listed, "$[0].id");
        String transactionId = JsonPath.read(listed, "$[0].transactionIds[0]");

        String before = mockMvc.perform(get("/api/v1/transactions/" + transactionId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.externalReference").value("TXN-2"))
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andReturn()
            .getResponse()
            .getContentAsString();
        int amount = JsonPath.read(before, "$.amountMinorUnits");
        String updatedAt = JsonPath.read(before, "$.updatedAt");

        mockMvc.perform(get("/api/v1/exceptions/" + exceptionId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(exceptionId))
            .andExpect(jsonPath("$.institutionId").value(institutionId))
            .andExpect(jsonPath("$.description").value("TXN-2 amounts differ: 25000 and 26000"));

        mockMvc.perform(patch("/api/v1/exceptions/" + exceptionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"UNDER_INVESTIGATION\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UNDER_INVESTIGATION"))
            .andExpect(jsonPath("$.history.length()").value(2))
            .andExpect(jsonPath("$.history[0].status").value("OPEN"))
            .andExpect(jsonPath("$.history[1].status").value("UNDER_INVESTIGATION"));

        mockMvc.perform(patch("/api/v1/exceptions/" + exceptionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"OPEN\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(
                    "exception status cannot change from UNDER_INVESTIGATION to OPEN"));

        mockMvc.perform(patch("/api/v1/exceptions/" + exceptionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"RESOLVED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RESOLVED"))
            .andExpect(jsonPath("$.history.length()").value(3))
            .andExpect(jsonPath("$.history[2].status").value("RESOLVED"));

        mockMvc.perform(patch("/api/v1/exceptions/" + exceptionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"UNDER_INVESTIGATION\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(
                    "exception status cannot change from RESOLVED to UNDER_INVESTIGATION"));

        mockMvc.perform(get("/api/v1/transactions/" + transactionId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.amountMinorUnits").value(amount))
            .andExpect(jsonPath("$.updatedAt").value(updatedAt))
            .andExpect(jsonPath("$.externalReference").value("TXN-2"));
    }

    @Test
    void listFiltersByStatusAndType() throws Exception {
        String institutionId = createInstitution("EXC-FILTER");
        String ledgerId = createSource(institutionId, "Core ledger", "INTERNAL_LEDGER");
        String processorId = createSource(institutionId, "Card processor", "PAYMENT_PROCESSOR");
        postTransaction(ledgerId, "amount-ledger", transaction("TXN-2", "PAYMENT", 25000, "GBP", INSIDE));
        postTransaction(processorId, "amount-processor", transaction("TXN-2", "PAYMENT", 26000, "GBP", INSIDE));
        postTransaction(ledgerId, "missing-ledger", transaction("TXN-4", "PAYMENT", 1000, "GBP", INSIDE));

        mockMvc.perform(post("/api/v1/institutions/" + institutionId + "/reconciliation-runs")
                .contentType(MediaType.APPLICATION_JSON)
                .content(runRequest(ledgerId, processorId)))
            .andExpect(status().isCreated());

        String open = mockMvc.perform(get("/api/v1/institutions/" + institutionId + "/exceptions")
                .param("status", "OPEN"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andReturn()
            .getResponse()
            .getContentAsString();
        String amountExceptionId = JsonPath.read(open, "$[0].id");
        String missingExceptionId = JsonPath.read(open, "$[1].id");

        mockMvc.perform(patch("/api/v1/exceptions/" + amountExceptionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"RESOLVED\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RESOLVED"))
            .andExpect(jsonPath("$.history.length()").value(2))
            .andExpect(jsonPath("$.history[1].status").value("RESOLVED"));

        mockMvc.perform(get("/api/v1/institutions/" + institutionId + "/exceptions")
                .param("status", "OPEN"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(missingExceptionId));

        mockMvc.perform(get("/api/v1/institutions/" + institutionId + "/exceptions")
                .param("status", "RESOLVED"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(amountExceptionId));

        mockMvc.perform(get("/api/v1/institutions/" + institutionId + "/exceptions")
                .param("type", "AMOUNT_MISMATCH"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].type").value("AMOUNT_MISMATCH"));

        mockMvc.perform(patch("/api/v1/exceptions/" + missingExceptionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"OPEN\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("exception status is already OPEN"));
    }

    @Test
    void missingExceptionAndInstitutionReturnNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/exceptions/00000000-0000-0000-0000-000000000000"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value(
                    "reconciliation exception not found: 00000000-0000-0000-0000-000000000000"));

        mockMvc.perform(patch("/api/v1/exceptions/00000000-0000-0000-0000-000000000000")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"RESOLVED\"}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value(
                    "reconciliation exception not found: 00000000-0000-0000-0000-000000000000"));

        mockMvc.perform(get("/api/v1/institutions/00000000-0000-0000-0000-000000000000/exceptions"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value(
                    "institution not found: 00000000-0000-0000-0000-000000000000"));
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
                .content("{\"name\":\"Exception Bank\",\"code\":\"" + code + "\"}"))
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
