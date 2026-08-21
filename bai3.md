# BÁO CÁO KỸ THUẬT: KHẮC PHỤC LỖI CHIA NHỎ VĂN BẢN SAI CÁCH (BAD CHUNKING STRATEGY)

## Phần 1: Tiêu đề bài tập và tóm tắt yêu cầu

- **Tiêu đề bài tập**: BÀI 3: Đọc hiểu & Dò lỗi - Khắc phục lỗi chia nhỏ văn bản sai cách (Bad Chunking Strategy) (Mức độ Giỏi)
- **Tóm tắt yêu cầu**:
  - Phân tích và chỉ ra lỗi cấu hình nghiêm trọng trong dòng mã nguồn `TokenTextSplitter(100, 0, 1, 1000, true)` khiến hệ thống mất mát ngữ nghĩa (Semantic loss).
  - Giải thích hiện tượng xảy ra tại ranh giới (boundary) cắt khi người dùng tìm kiếm thông tin quy trình bảo hành (ví dụ: lỗi sọc màn hình sau 7 ngày).
  - Thiết kế và lập trình giải pháp refactor lại quy trình Ingest tài liệu dạng Markdown bằng Java để giải quyết triệt để lỗi phân mảnh dữ liệu.

---

## Phần 2: Giả lập nội dung cuộc trò chuyện thực tế với AI

### 1. Câu lệnh Prompt gửi cho AI để giải quyết bài toán

```text
Chào AI, tôi đang gặp lỗi nghiêm trọng với hệ thống RAG (Retrieval-Augmented Generation) khi nạp tài liệu CRM bảo hành sản phẩm dài 10,000 từ định dạng Markdown. 
Mã nguồn hiện tại sử dụng cấu hình:
TokenTextSplitter(100, 0, 1, 1000, true);

Khi hỏi: "Nếu thiết bị bị sọc màn hình sau 7 ngày mua thì được đổi mới hay sửa chữa?", chatbot báo không tìm thấy thông tin mặc dù trong Markdown gốc có ghi rõ điều khoản này.

Hãy phân tích chi tiết lỗi sai cốt lõi từ cấu hình này (bàn sâu về hiện tượng ranh giới cắt - boundary split và semantic loss đối với tiếng Việt).
Sau đó, hãy đề xuất chiến lược tối ưu và viết một phương thức ingest(Resource resource) hoàn chỉnh bằng Java sử dụng Spring AI. Chiến lược cần kết hợp bảo toàn cấu trúc phân cấp Markdown (#, ##, ###) và làm giàu ngữ nghĩa (Context Enrichment) trước khi lưu vào Vector Database. Hãy tổ chức thành một dự án Spring Boot hoàn chỉnh.
```

### 2. Tóm tắt nội dung phản hồi từ AI

AI đã phân tích và chỉ ra các nguyên nhân lỗi cụ thể như sau:

1. **Kích thước Chunk quá nhỏ (100 tokens)**: 
   - Với cấu hình `100` tokens tối đa, một chunk tiếng Việt thực tế chỉ chứa khoảng 50 - 65 từ do cơ chế Tokenizer (ví dụ: Tiktoken) chia tách các từ tiếng Việt có dấu thành nhiều token đơn vị nhỏ. 
   - Một quy trình bảo hành thường chứa nhiều vế ràng buộc phức tạp, kích thước quá nhỏ sẽ băm nát quy trình này thành nhiều câu cụt lủn.

2. **Ranh giới cắt (Boundary Split) & Không có Overlap**:
   - Do cấu hình không có lượng gối đầu (Overlap = 0), ranh giới cắt sẽ chặt đứt câu ngay giữa chừng. 
   - *Ví dụ thực tế*: Câu điều kiện "Nếu thiết bị bị sọc màn hình sau 7 ngày" bị rơi vào Chunk A, còn câu kết quả "thì được đổi mới 1-đổi-1" lại bị đẩy sang Chunk B. 
   - Khi người dùng hỏi về "sọc màn hình sau 7 ngày", hệ thống Vector Search tìm được Chunk A nhưng Chunk A hoàn toàn thiếu vế câu trả lời. Ngược lại, Chunk B có câu trả lời nhưng thiếu điều kiện sàng lọc nên Vector Similarity Score rất thấp và bị loại bỏ.

3. **Không nhận diện cấu trúc Markdown**:
   - `TokenTextSplitter` cắt thuần túy theo ký tự/token nên phá nát định dạng tiêu đề, danh sách (`-`, `1.`) và bảng so sánh dịch vụ trong file CRM.

### 3. Giải pháp Khắc phục Tối ưu được đề xuất

- **Chiến lược Phân mảnh phân cấp (Hierarchical Parsing)**: Tách file Markdown theo các đề mục tiêu đề (`#`, `##`, `###`) để giữ nguyên cấu trúc phân vùng logic của tài liệu bảo hành.
- **Làm giàu ngữ nghĩa (Context Enrichment / Contextual Chunking)**: Lưu lại đường dẫn ngữ cảnh (Ví dụ: `[Danh mục quy trình: Hướng dẫn bảo hành > Thiết bị di động > Lỗi màn hình]`) và nối trực tiếp vào phần đầu nội dung của từng chunk nhỏ trước khi vector hóa. Việc này đảm bảo cho dù chunk bị cắt nhỏ, nó vẫn mang đầy đủ ngữ cảnh của chương lớn.
- **Điều chỉnh tham số TokenTextSplitter tối ưu**: Tăng `chunkSize` lên 800 tokens, giới hạn tối thiểu 250 tokens nhằm bao quát trọn vẹn ngữ nghĩa các điều khoản bảo hành tiếng Việt.
- **Mã nguồn Java**: Cung cấp dự án Spring Boot hoàn chỉnh gồm `pom.xml`, `DemoApplication`, `VectorStoreConfig` mock và dịch vụ xử lý thông minh `DocumentIngestionService`.