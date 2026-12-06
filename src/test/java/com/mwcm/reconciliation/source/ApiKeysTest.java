package com.mwcm.reconciliation.source;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ApiKeysTest {
    @Test
    void hashMatchesOnlyTheIssuedKey() {
        String apiKey = ApiKeys.generate();
        String hash = ApiKeys.hash(apiKey);

        assertTrue(ApiKeys.matches(apiKey, hash));
        assertFalse(ApiKeys.matches("other-api-key", hash));
        assertFalse(ApiKeys.matches(" ", hash));
    }
}
