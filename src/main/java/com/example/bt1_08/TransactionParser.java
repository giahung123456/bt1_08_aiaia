package com.example.bt1_08;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class TransactionParser {

    private static final Logger logger = LoggerFactory.getLogger(TransactionParser.class);
    private static final Set<String> VALID_STATUSES = Set.of("SUCCESS", "FAILED");
    private final ObjectMapper objectMapper;

    public TransactionParser() {
        this.objectMapper = new ObjectMapper();
    }

    public TransactionParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<TransactionDTO> parseTransactions(String jsonRaw) {
        List<TransactionDTO> validTransactions = new ArrayList<>();

        if (jsonRaw == null || jsonRaw.trim().isEmpty()) {
            logger.warn("Chuỗi JSON thô rỗng hoặc null.");
            return validTransactions;
        }

        try {
            JsonNode rootNode = objectMapper.readTree(jsonRaw);

            if (!rootNode.isArray()) {
                logger.error("Dữ liệu JSON đầu vào không phải là một danh sách (Array).");
                return validTransactions;
            }

            int index = 0;
            for (JsonNode node : rootNode) {
                index++;
                try {
                    TransactionDTO dto = parseSingleNode(node, index);
                    if (dto != null) {
                        validTransactions.add(dto);
                    }
                } catch (Exception e) {
                    logger.error("Lỗi không xác định khi xử lý dòng giao dịch thứ {}: {}. Node content: {}", 
                            index, e.getMessage(), node.toString());
                }
            }

        } catch (Exception e) {
            logger.error("Lỗi cú pháp JSON nghiêm trọng, không thể parse chuỗi đầu vào: {}", e.getMessage());
        }

        return validTransactions;
    }

    private TransactionDTO parseSingleNode(JsonNode node, int index) {
        if (!node.isObject()) {
            logger.warn("[Dòng {}] Phân tử không phải là JSON Object: {}", index, node.toString());
            return null;
        }

        // 1. Kiểm duyệt ID
        if (!node.hasNonNull("id")) {
            logger.warn("[Dòng {}] Bỏ qua giao dịch do thiếu trường 'id'. Data: {}", index, node.toString());
            return null;
        }
        String id = node.get("id").asText().trim();
        if (id.isEmpty()) {
            logger.warn("[Dòng {}] Bỏ qua giao dịch do 'id' bị rỗng. Data: {}", index, node.toString());
            return null;
        }

        // 2. Kiểm duyệt Amount (Số tiền > 0 và đúng định dạng số)
        if (!node.hasNonNull("amount")) {
            logger.warn("[Dòng {}] Giao dịch ID '{}' thiếu trường 'amount'.", index, id);
            return null;
        }
        BigDecimal amount;
        try {
            String amountStr = node.get("amount").asText();
            amount = new BigDecimal(amountStr);
        } catch (NumberFormatException e) {
            logger.warn("[Dòng {}] Giao dịch ID '{}' có 'amount' không phải là số hợp lệ: '{}'.", 
                    index, id, node.get("amount").asText());
            return null;
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            logger.warn("[Dòng {}] Giao dịch ID '{}' bị bỏ qua do 'amount' (={}) <= 0.", index, id, amount);
            return null;
        }

        // 3. Kiểm duyệt Status (Chỉ nhận SUCCESS hoặc FAILED)
        if (!node.hasNonNull("status")) {
            logger.warn("[Dòng {}] Giao dịch ID '{}' thiếu trường 'status'.", index, id);
            return null;
        }
        String status = node.get("status").asText().trim();
        if (!VALID_STATUSES.contains(status)) {
            logger.warn("[Dòng {}] Giao dịch ID '{}' bị bỏ qua do 'status' không hợp lệ: '{}'. (Chỉ chấp nhận SUCCESS/FAILED)", 
                    index, id, status);
            return null;
        }

        // 4. Kiểm duyệt TransactionDate (Chuyển đổi sang LocalDateTime)
        if (!node.hasNonNull("transactionDate")) {
            logger.warn("[Dòng {}] Giao dịch ID '{}' thiếu trường 'transactionDate'.", index, id);
            return null;
        }
        String dateStr = node.get("transactionDate").asText().trim();
        LocalDateTime localDateTime = parseDateTime(dateStr);
        if (localDateTime == null) {
            logger.warn("[Dòng {}] Giao dịch ID '{}' có 'transactionDate' sai định dạng: '{}'.", index, id, dateStr);
            return null;
        }

        return new TransactionDTO(id, amount, status, localDateTime);
    }

    private LocalDateTime parseDateTime(String dateStr) {
        // Thử parse theo chuẩn ISO-8601 (ví dụ: 2026-06-29T09:30:00)
        try {
            return LocalDateTime.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException ignored) {}

        // Fallback: Thử parse theo định dạng phổ biến của hệ thống cũ (ví dụ: yyyy-MM-dd HH:mm:ss)
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            return LocalDateTime.parse(dateStr, formatter);
        } catch (DateTimeParseException ignored) {}

        return null;
    }
}
