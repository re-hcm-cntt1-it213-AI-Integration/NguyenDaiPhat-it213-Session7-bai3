package com.example.demo.config;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.ArrayList;

@Configuration
public class VectorStoreConfig {

    @Bean
    public VectorStore vectorStore() {
        return new VectorStore() {
            private final List<Document> db = new ArrayList<>();

            @Override
            public void accept(List<Document> documents) {
                db.addAll(documents);
                System.out.println("[SYSTEM] Đã nạp thành công " + documents.size() + " chunks vào Vector Database.");
                for (int i = 0; i < Math.min(2, documents.size()); i++) {
                    System.out.println("----------------------------------------");
                    System.out.println("Chunk #" + (i + 1) + " Metadata: " + documents.get(i).getMetadata());
                    System.out.println("Chunk #" + (i + 1) + " Content Preview:\n" + 
                        documents.get(i).getContent().substring(0, Math.min(180, documents.get(i).getContent().length())) + "...");
                }
            }

            @Override
            public List<Document> similaritySearch(String query) {
                return db;
            }

            @Override
            public List<Document> similaritySearch(org.springframework.ai.vectorstore.SearchRequest request) {
                return db;
            }
        };
    }
}