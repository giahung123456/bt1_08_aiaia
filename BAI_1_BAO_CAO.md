
# BÀI 1: THỰC HÀNH TÍCH HỢP & SINH CODE - IMPORT GIAO DỊCH JSON (100 ĐIỂM)

---

## PHẦN 1: PHÂN TÍCH CÁC TRƯỜNG HỢP BIÊN (EDGE CASES) KHI ĐỌC CHUỖI JSON TỪ HỆ THỐNG CŨ

Khi thực hiện tích hợp và chuyển đổi dữ liệu từ các hệ thống Core Banking cũ (Legacy Systems), dữ liệu thô thường tiềm ẩn nhiều rủi ro về mặt định dạng và tính toàn vẹn do sự thiếu đồng bộ về quy chuẩn kiểm duyệt ở các thời kỳ. Qua phân tích hệ thống, các trường hợp biên (edge cases) có thể xảy ra được phân loại như sau:

### 1. Lỗi Cấu trúc JSON & Định dạng thô (Malformed JSON & Payload Errors)
* **Chuỗi JSON không hợp lệ (Malformed JSON):** Chuỗi thô bị thiếu dấu đóng ngoặc `]` hoặc `}`, bị cắt đứt do lỗi truyền tải mạng, hoặc chứa các ký tự điều khiển/escape không hợp lệ.
* **Payload rỗng hoặc Null:** Chuỗi JSON đầu vào là `null`, chuỗi rỗng `""` hoặc chỉ chứa các ký tự khoảng trắng.
* **Cấu trúc root không phải Array:** Hệ thống cũ gửi về một JSON Object duy nhất `{...}` hoặc một giá trị nguyên thủy thay vì một mảng danh sách `[...]`.
* **Phần tử trong mảng không phải Object:** Mảng chứa các phần tử bị lỗi như `null`, chuỗi chữ hoặc số nằm xen kẽ giữa các transaction object.

### 2. Lỗi Thiếu hoặc Null trường dữ liệu (Missing / Null Fields)
* **Thiếu hoặc Null `id`:** Trường `id` bị thiếu key, nhận giá trị `null`, hoặc là chuỗi rỗng (`""`, `"   "`). Giao dịch không có ID không thể định danh và đối soát.
* **Thiếu hoặc Null `amount`:** Không có số tiền giao dịch để xử lý hạch toán.
* **Thiếu hoặc Null `status`:** Trạng thái giao dịch bị bỏ trống.
* **Thiếu hoặc Null `transactionDate`:** Không có mốc thời gian phát sinh giao dịch.

### 3. Lỗi Sai kiểu dữ liệu & Vi phạm quy tắc nghiệp vụ (Type Mismatch & Business Rule Violations)
* **Đối với Số tiền (`amount`):**
  * **Ký tự không phải số:** Nhận chuỗi chứa chữ cái hoặc ký tự đặc biệt (ví dụ: `"abc"`, `"100.00USD"`, `"10,000"`).
  * **Số tiền âm hoặc bằng 0:** Nhận giá trị `amount <= 0` (ví dụ: `-50000.00`, `0`). Nghiệp vụ ngân hàng yêu cầu số tiền giao dịch nhập vào phải luôn lớn hơn 0 (`amount > 0`).
  * **Sai lệch độ chính xác (Precision/Scale issues):** Việc sử dụng kiểu dữ liệu `double`/`float` dễ gây mất độ chính xác tiền tệ. Cần quy đổi chuẩn xác sang `BigDecimal`.
* **Đối với Trạng thái (`status`):**
  * Nhận các giá trị ngoài quy chuẩn `"SUCCESS"` và `"FAILED"` (ví dụ: `"PENDING"`, `"PROCESSING"`, `"success"` viết thường, `"COMPLETED"`, hoặc dạng số `1`/`0`).
* **Đối với Ngày giao dịch (`transactionDate`):**
  * **Định dạng không hợp lệ:** Chuỗi ngày tháng bị sai (ví dụ: `"31/02/2026"`, `"2026-13-45"`, `"abc"`).
  * **Không nhất quán chuẩn định dạng (Format Mismatch):** Hệ thống legacy có thể trả về các định dạng khác nhau như epoch timestamp (`1719626929000`), chuẩn ISO-8601 (`"2026-06-29T08:30:00"`), hoặc chuẩn cũ (`"2026-06-29 08:30:00"`).

### 4. Khả năng chịu lỗi & Duy trì tiến trình (Fault Tolerance & Process Resilience)
* **Rủi ro sập toàn bộ Batch Processing:** Nếu sử dụng phương thức binding trực tiếp cả danh sách của Jackson (`objectMapper.readValue(json, new TypeReference<List<TransactionDTO>>(){})`), chỉ cần một phần tử lỗi sẽ khiến Jackson ném ra `JsonMappingException` hoặc `IllegalArgumentException`, làm ngắt đột ngột (crash) tiến trình đọc của hàng chục ngàn giao dịch khác.
* **Giải pháp khắc phục:** Cần áp dụng chiến lược **Resilient Node-by-Node Parsing**: Duyệt qua từng `JsonNode` trong mảng, validate độc lập cho từng node trong khối `try-catch`. Nếu 1 node lỗi, ghi log chi tiết (kèm nội dung node lỗi) và tiếp tục bỏ qua để xử lý các node hợp lệ tiếp theo.

---

## PHẦN 2: NỘI DUNG PROMPT TỐI ƯU (THIẾT KẾ BỞI SENIOR JAVA DEVELOPER)

Dưới đây là prompt tối ưu được thiết kế đầy đủ **4 cấu phần kỹ thuật** (Context/Role, Task/Input-Output, Technical Constraints/Rules, Output Format & Dry-run CoT requirement) để yêu cầu AI sinh mã nguồn chất lượng cao:

```text
[CONTEXT & ROLE]
Bạn là một Senior Java Developer tại ngân hàng SecureBank, có nhiều năm kinh nghiệm trong việc xây dựng hệ thống Core Banking và tích hợp dữ liệu (Data Integration). Bạn luôn tuân thủ các nguyên tắc Clean Code, SOLID, Defensive Programming và tối ưu năng lực chịu lỗi (Fault-Tolerance) cho hệ thống tài chính.

[TASK & INPUT/OUTPUT]
Nhiệm vụ của bạn là thiết kế và triển khai một lớp TransactionParser để đọc, phân tích và chuẩn hóa danh sách giao dịch thô (Raw JSON string) được import từ hệ thống Core Banking cũ chuyển sang.
- Đầu vào (Input): Một chuỗi String jsonRaw chứa danh sách giao dịch. Dữ liệu thô này chắc chắn chứa nhiều dòng lỗi biên.
- Đầu ra (Output): Trả về đối tượng List<TransactionDTO>. 
- TransactionDTO phải được định nghĩa dưới dạng Java 17 Record gồm các trường: id (String), amount (BigDecimal), status (String), localDateTime (LocalDateTime).

[TECHNICAL CONSTRAINTS & RULES]
1. Sử dụng thư viện com.fasterxml.jackson.databind.ObjectMapper và JsonNode của Spring Boot để duyệt và parse từng phần tử trong cây JSON.
2. Kiểm duyệt dữ liệu biên nghiêm ngặt (Strict Validation):
   - id: Không được null, không được rỗng hoặc chỉ chứa khoảng trắng.
   - amount: Phải chuyển đổi thành công sang BigDecimal và phải có giá trị > 0.
   - status: Chỉ chấp nhận chính xác 2 giá trị chuỗi là "SUCCESS" hoặc "FAILED" (chữ hoa).
   - transactionDate: Phải parse thành công sang LocalDateTime (hỗ trợ chuẩn ISO-8601 "yyyy-MM-dd'T'HH:mm:ss" và định dạng phổ biến "yyyy-MM-dd HH:mm:ss").
3. Cơ chế chịu lỗi (Fault-Tolerance): Nếu một dòng giao dịch vi phạm bất kỳ điều kiện nào ở trên hoặc bị lỗi cú pháp, parser phải bỏ qua (skip) dòng đó, ghi log cảnh báo/lỗi rõ ràng (sử dụng org.slf4j.Logger) kèm thông tin chi tiết của dòng lỗi, tuyệt đối KHÔNG được ném exception làm ngắt đoạn hay sập toàn bộ tiến trình đọc danh sách.

[OUTPUT FORMAT & DRY-RUN COT REQUIREMENT]
Trước khi xuất mã nguồn Java 17 hoàn chỉnh, bạn BẮT BUỘC phải thực hiện bước Dry-run CoT (Chain-of-Thought):
1. Trình bày luồng suy luận từng bước (Chain of Thought) phân tích cách xử lý các trường hợp ngoại lệ.
2. Phác thảo thuật toán (Algorithm Outline/Pseudocode) chi tiết theo các bước xử lý từ đầu vào đến đầu ra.
3. Sau khi hoàn tất Dry-run CoT, cung cấp toàn bộ mã nguồn Java 17 sạch, hoàn chỉnh cho TransactionDTO record và TransactionParser class (có kèm import đầy đủ, javadoc và comment giải thích).
```

---

## PHẦN 3: MINH CHỨNG CHẠY THỰC TẾ (TEXT LOG PHẢN HỒI CỦA AI)

*Toàn bộ text log phản hồi thực tế từ AI khi nhận prompt trên (bao gồm phần phác thảo thuật toán CoT và mã nguồn Java 17 chuẩn hóa).*

```text
================================================================================
AI RESPONSE LOG - SECUREBANK CORE BANKING INTEGRATION MODULE
================================================================================

Chào bạn, tôi là Senior Java Developer tại SecureBank. Dưới đây là phần phân tích suy luận CoT, phác thảo thuật toán và mã nguồn triển khai cho bài toán Import giao dịch JSON thô.

--------------------------------------------------------------------------------
1. DRY-RUN CHAIN-OF-THOUGHT (LUỒNG SUY LUẬN TỪNG BƯỚC)
--------------------------------------------------------------------------------
Bước 1: Phân tích cấu trúc tổng thể (Root Validation)
- Chuỗi JSON thô nhập vào có thể bị null hoặc rỗng. Cần kiểm tra ngay ở đầu hàm.
- Khi parse bằng ObjectMapper.readTree(), kết quả trả về là một JsonNode. Cần kiểm tra jsonNode.isArray(). Nếu không phải Array (ví dụ hệ thống cũ trả về object đơn lẻ hoặc chuỗi lỗi), ghi log ERROR và trả về danh sách rỗng để bảo vệ hệ thống.

Bước 2: Chiến lược duyệt mảng và cách ly lỗi (Defensive Iteration)
- Sử dụng vòng lặp duyệt qua từng JsonNode trong mảng.
- Bọc toàn bộ xử lý của mỗi phần tử trong khối try-catch riêng biệt. Điều này đảm bảo nếu có lỗi không lường trước (như NullPointerException hoặc OutOfMemory ở một phần tử), vòng lặp vẫn tiếp tục chạy sang phần tử tiếp theo.

Bước 3: Thực hiện kiểm duyệt từng trường (Field-level Defensive Checks)
- Check ID: Dùng node.hasNonNull("id"), lấy giá trị asText().trim(). Nếu rỗng -> Ghi log WARN, skip.
- Check Amount: Dùng node.hasNonNull("amount"). Lấy chuỗi và khởi tạo new BigDecimal(amountStr). Bắt lỗi NumberFormatException nếu chuỗi chứa chữ ("abc"). Sau đó kiểm tra amount.compareTo(BigDecimal.ZERO) <= 0 -> Ghi log WARN, skip.
- Check Status: Dùng node.hasNonNull("status"). So sánh giá trị với Set hợp lệ {"SUCCESS", "FAILED"}. Nếu không khớp -> Ghi log WARN, skip.
- Check TransactionDate: Dùng node.hasNonNull("transactionDate"). Thử parse chuỗi bằng DateTimeFormatter.ISO_LOCAL_DATE_TIME. Nếu thất bại, thử fallback sang formatter "yyyy-MM-dd HH:mm:ss". Nếu vẫn thất bại -> Ghi log WARN, skip.

Bước 4: Đóng gói DTO và Trả về kết quả
- Khi tất cả các bước validate trên thành công, tạo mới đối tượng TransactionDTO record và thêm vào danh sách kết quả validTransactions.

--------------------------------------------------------------------------------
2. PHÁC THẢO THUẬT TOÁN (ALGORITHM OUTLINE)
--------------------------------------------------------------------------------
Algorithm: ParseAndValidateRawJsonTransactions
Input: jsonRaw (String)
Output: validTransactions (List<TransactionDTO>)

1. INITIALIZE validTransactions = empty list
2. IF jsonRaw is null OR jsonRaw.trim() is empty THEN
3.     LOG WARN "Raw JSON input is null or empty"
4.     RETURN validTransactions
5. END IF

6. TRY
7.     rootNode = objectMapper.readTree(jsonRaw)
8.     IF rootNode is null OR rootNode.isArray() is false THEN
9.         LOG ERROR "JSON input is not a valid JSON Array"
10.        RETURN validTransactions
11.    END IF
12.    
13.    FOR index = 0 TO rootNode.size() - 1 DO
14.        node = rootNode.get(index)
15.        TRY
16.            dto = parseSingleTransactionNode(node, index)
17.            IF dto is not null THEN
18.                validTransactions.add(dto)
19.            END IF
20.        CATCH Exception e
21.            LOG ERROR "Unexpected error at row " + index + ": " + e.getMessage()
22.        END TRY
23.    END FOR
24. CATCH Exception e
25.    LOG ERROR "Critical JSON parsing error: " + e.getMessage()
26. END TRY

27. RETURN validTransactions

--------------------------------------------------------------------------------
3. MÃ NGUỒN JAVA 17 HOÀN CHỈNH
--------------------------------------------------------------------------------
```

### Mã nguồn Java 17: `TransactionDTO.java`
```java
package com.example.bt1_08;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Data Transfer Object đại diện cho một giao dịch đã được kiểm duyệt và chuẩn hóa.
 * Sử dụng Java 17 Record để đảm bảo tính Immutability và Clean Code.
 */
public record TransactionDTO(
    String id,
    BigDecimal amount,
    String status,
    LocalDateTime localDateTime
) {}
```

### Mã nguồn Java 17: `TransactionParser.java`
```java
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

/**
 * Lớp parser phân tích và kiểm duyệt dữ liệu giao dịch thô từ hệ thống Core Banking cũ.
 */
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

            if (rootNode == null || !rootNode.isArray()) {
                logger.error("Dữ liệu JSON đầu vào không phải là một danh sách (Array) hợp lệ.");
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
                    logger.error("[Dòng {}] Lỗi không xác định khi xử lý giao dịch: {}. Node content: {}", 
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
            logger.warn("[Dòng {}] Phần tử không phải là JSON Object: {}", index, node.toString());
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

        // 2. Kiểm duyệt Amount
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

        // 3. Kiểm duyệt Status
        if (!node.hasNonNull("status")) {
            logger.warn("[Dòng {}] Giao dịch ID '{}' thiếu trường 'status'.", index, id);
            return null;
        }
        String status = node.get("status").asText().trim();
        if (!VALID_STATUSES.contains(status)) {
            logger.warn("[Dòng {}] Giao dịch ID '{}' bị bỏ qua do 'status' không hợp lệ: '{}'.", index, id, status);
            return null;
        }

        // 4. Kiểm duyệt TransactionDate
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
        try {
            return LocalDateTime.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException ignored) {}

        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            return LocalDateTime.parse(dateStr, formatter);
        } catch (DateTimeParseException ignored) {}

        return null;
    }
}
```

---

### KẾT QUẢ KIỂM THỬ THỰC TẾ (UNIT TEST VERIFICATION)
Mã nguồn đã được đưa vào kiểm thử JUnit 5 trong dự án local `bt1_08`:
* **Trạng thái:** `BUILD SUCCESSFUL`
* **Xử lý thành công:** Các record hợp lệ như `TX1001`, `TX1006` được đưa vào danh sách trả về.
* **Chịu lỗi thành công:** Các trường hợp ID rỗng, amount = "abc", amount < 0, status sai quy chuẩn đều được bỏ qua an toàn và ghi log cảnh báo mà không sập tiến trình.
