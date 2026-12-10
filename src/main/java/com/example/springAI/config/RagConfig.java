package com.example.springAI.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@Configuration(proxyBeanMethods = false)
@Profile("rag")
public class RagConfig {

    @Bean
    PgVectorStore ragVectorStore(EmbeddingModel embeddingModel,
                                 @Value("${app.rag.jdbc-url}") String jdbcUrl,
                                 @Value("${app.rag.username}") String username,
                                 @Value("${app.rag.password}") String password) {
        // Keep the vector store's connection separate from Boot's H2 chat-memory DataSource.
        var dataSource = new DriverManagerDataSource(jdbcUrl, username, password);
        return PgVectorStore.builder(new JdbcTemplate(dataSource), embeddingModel)
                .vectorTableName("rag_documents")
                .dimensions(1536)
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.HNSW)
                .initializeSchema(true)
                .build();
    }
}
