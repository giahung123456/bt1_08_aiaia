package com.example.bt1_08;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransactionParserTest {

    @Test
    void testParseTransactionsWithRawJson() {
        String rawJson = """
            [
                {
                    "id": "TX1001",
                    "amount": 1500000.50,
                    "status": "SUCCESS",
                    "transactionDate": "2026-06-29T08:30:00"
                },
                {
                    "id": "",
                    "amount": 500000,
                    "status": "SUCCESS",
                    "transactionDate": "2026-06-29T08:31:00"
                },
                {
                    "id": "TX1003",
                    "amount": "abc",
                    "status": "SUCCESS",
                    "transactionDate": "2026-06-29T08:32:00"
                },
                {
                    "id": "TX1004",
                    "amount": -200000,
                    "status": "SUCCESS",
                    "transactionDate": "2026-06-29T08:33:00"
                },
                {
                    "id": "TX1005",
                    "amount": 300000,
                    "status": "PENDING",
                    "transactionDate": "2026-06-29T08:34:00"
                },
                {
                    "id": "TX1006",
                    "amount": 450000.00,
                    "status": "FAILED",
                    "transactionDate": "2026-06-29 08:35:00"
                },
                {
                    "id": "TX1007",
                    "amount": 1000000,
                    "status": "SUCCESS",
                    "transactionDate": "2026/06/29"
                }
            ]
            """;

        TransactionParser parser = new TransactionParser();
        List<TransactionDTO> result = parser.parseTransactions(rawJson);

        assertNotNull(result);
        assertEquals(2, result.size());

        assertEquals("TX1001", result.get(0).id());
        assertEquals("SUCCESS", result.get(0).status());

        assertEquals("TX1006", result.get(1).id());
        assertEquals("FAILED", result.get(1).status());
    }
}
