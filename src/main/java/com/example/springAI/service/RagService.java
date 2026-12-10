package com.example.springAI.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Profile("rag")
public class RagService {

    private static final Map<String, String> SAMPLE_DOCUMENTS = Map.of(
            "iphone-15", "The iPhone 15 uses the A16 Bionic chip and has a 48-megapixel main camera.",
            "iphone-14", "The iPhone 14 introduced Crash Detection and Emergency SOS via satellite.",
            "macbook-air-m1", "The MacBook Air introduced in November 2020 uses the Apple M1 chip."
    );

    private final VectorStore vectorStore;
    private final ChatClient chatClient;
    private final int topK;
    private final double similarityThreshold;

    public RagService(VectorStore ragVectorStore, ChatClient chatClient,
                      @Value("${app.rag.top-k}") int topK,
                      @Value("${app.rag.similarity-threshold}") double similarityThreshold) {
        if (topK < 1) {
            throw new IllegalArgumentException("app.rag.top-k must be at least 1");
        }
        if (!Double.isFinite(similarityThreshold) || similarityThreshold < 0 || similarityThreshold > 1) {
            throw new IllegalArgumentException("app.rag.similarity-threshold must be between 0 and 1");
        }
        this.vectorStore = ragVectorStore;
        this.topK = topK;
        this.similarityThreshold = similarityThreshold;
        this.chatClient = chatClient.mutate()
                .defaultSystem("Answer using the retrieved context. If it does not contain the answer, say so.")
                .defaultAdvisors(QuestionAnswerAdvisor.builder(ragVectorStore)
                        .searchRequest(searchRequest().build())
                        .build())
                .build();
    }

    public int loadSamples() {
        List<Document> documents = SAMPLE_DOCUMENTS.entrySet().stream()
                .map(entry -> new Document(
                        UUID.nameUUIDFromBytes(("rag-sample:" + entry.getKey()).getBytes(StandardCharsets.UTF_8)).toString(),
                        entry.getValue(), Map.of("source", entry.getKey())))
                .toList();
        vectorStore.add(documents);
        return documents.size();
    }

    public List<Document> search(String query) {
        return vectorStore.similaritySearch(searchRequest().query(query).build());
    }

    public String ask(String question) {
        return chatClient.prompt().user(question).call().content();
    }

    private SearchRequest.Builder searchRequest() {
        return SearchRequest.builder().topK(topK).similarityThreshold(similarityThreshold);
    }
}
