package com.example.springAI.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ChatMemoryJDBCService {

    private final ChatClient chatClient;
    private final JdbcChatMemoryRepository repository;

    public ChatMemoryJDBCService(ChatClient chatClient, JdbcChatMemoryRepository repository) {
        this.repository = repository;
        ChatMemory memory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(repository)
                .maxMessages(10)
                .build();
        this.chatClient = chatClient.mutate()
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(memory).build())
                .build();
    }

    public synchronized String chat(String conversationId, String request) {
        return chatClient.prompt()
                .advisors(advisors -> advisors.param(ChatMemory.CONVERSATION_ID, conversationId))
                .user(request)
                .call()
                .content();
    }

    public List<String> listConversationIds() {
        return repository.findConversationIds();
    }

    public List<Message> getMessages(String conversationId) {
        return repository.findByConversationId(conversationId);
    }
}
