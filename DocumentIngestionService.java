package com.example.demo.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DocumentIngestionService {

    private final VectorStore vectorStore;

    @Autowired
    public DocumentIngestionService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    /**
     * Ingests a CRM markdown guideline document into the Vector Database
     * using a highly optimized semantic and contextual chunking strategy.
     */
    public void ingest(Resource resource) {
        // 1. Phân tích tài liệu gốc theo cấu trúc Markdown (Hierarchical Parsing) để giữ ngữ cảnh tiêu đề.
        List<Document> structuredDocs = parseMarkdownWithContext(resource);

        // 2. Định nghĩa cấu hình TokenTextSplitter tối ưu cho tiếng Việt và nghiệp vụ CRM.
        // Chunk size: 800 tokens (đủ lớn để chứa một quy trình bảo hành hoàn chỉnh).
        // Min chunk size limit: 250 tokens.
        // Min chunk length: 50.
        // Max num chunks: 5000.
        // Keep delimiters: true.
        TokenTextSplitter splitter = new TokenTextSplitter(800, 250, 50, 5000, true);

        // 3. Thực hiện phân mảnh tài liệu dựa trên danh sách các cấu trúc ngữ cảnh đã dựng.
        List<Document> splitDocs = splitter.apply(structuredDocs);

        // 4. Làm giàu ngữ nghĩa (Semantic Enrichment) bằng cách chèn Metadata danh mục trực tiếp
        // vào phần đầu nội dung text của từng chunk để tránh việc phân rã làm mất context.
        List<Document> enrichedDocs = enrichChunksWithContext(splitDocs);

        // 5. Lưu trữ các chunk tối ưu hóa vào Vector Database
        vectorStore.accept(enrichedDocs);
    }

    /**
     * Phân tích file Markdown và kế thừa ngữ cảnh theo các cấp độ Header (#, ##, ###).
     * Giúp giải quyết triệt để lỗi mất mát ngữ nghĩa ở các ranh giới cắt.
     */
    private List<Document> parseMarkdownWithContext(Resource resource) {
        List<Document> documents = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            
            String line;
            StringBuilder currentChunkText = new StringBuilder();
            
            String h1 = "";
            String h2 = "";
            String h3 = "";
            
            Pattern headerPattern = Pattern.compile("^(#{1,3})\\s+(.+)$");

            while ((line = reader.readLine()) != null) {
                Matcher matcher = headerPattern.matcher(line);
                if (matcher.matches()) {
                    // Lưu lại văn bản hiện tại của nhóm tiêu đề trước khi chuyển sang tiêu đề mới
                    if (currentChunkText.length() > 0) {
                        documents.add(createDocumentWithMetadata(currentChunkText.toString(), h1, h2, h3));
                        currentChunkText.setLength(0);
                    }

                    int level = matcher.group(1).length();
                    String title = matcher.group(2).trim();

                    if (level == 1) {
                        h1 = title;
                        h2 = "";
                        h3 = "";
                    } else if (level == 2) {
                        h2 = title;
                        h3 = "";
                    } else if (level == 3) {
                        h3 = title;
                    }
                }
                currentChunkText.append(line).append("\n");
            }

            if (currentChunkText.length() > 0) {
                documents.add(createDocumentWithMetadata(currentChunkText.toString(), h1, h2, h3));
            }

        } catch (IOException e) {
            throw new RuntimeException("Lỗi khi xử lý đọc tài liệu Markdown: " + e.getMessage(), e);
        }
        return documents;
    }

    private Document createDocumentWithMetadata(String text, String h1, String h2, String h3) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("h1", h1);
        metadata.put("h2", h2);
        metadata.put("h3", h3);
        
        StringBuilder path = new StringBuilder();
        if (!h1.isEmpty()) path.append(h1);
        if (!h2.isEmpty()) path.append(" > ").append(h2);
        if (!h3.isEmpty()) path.append(" > ").append(h3);
        metadata.put("category_path", path.toString());

        return new Document(text, metadata);
    }

    /**
     * Làm giàu văn bản cho từng chunk bằng cách thêm Header Context Path vào trước nội dung.
     * Giải pháp này tăng tính chính xác khi Embedding và Matching câu hỏi chi tiết.
     */
    private List<Document> enrichChunksWithContext(List<Document> chunks) {
        List<Document> enriched = new ArrayList<>();
        for (Document chunk : chunks) {
            String categoryPath = (String) chunk.getMetadata().getOrDefault("category_path", "");
            if (!categoryPath.isEmpty()) {
                String enrichedText = "[Danh mục quy trình: " + categoryPath + "]\n" + chunk.getContent();
                enriched.add(new Document(enrichedText, chunk.getMetadata()));
            } else {
                enriched.add(chunk);
            }
        }
        return enriched;
    }
}