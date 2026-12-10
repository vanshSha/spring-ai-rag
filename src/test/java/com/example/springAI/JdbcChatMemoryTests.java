package com.example.springAI;

import com.example.springAI.controller.chatmemoryjdbccontroller.ChatController;
import com.example.springAI.service.ChatMemoryJDBCService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.ai.openai.api-key=test-only")
class JdbcChatMemoryTests {

    @Autowired
    JdbcChatMemoryRepository repository;

    @Test
    void reusesHistoryOnlyForTheRequestedConversation() throws Exception {
        List<Prompt> prompts = new ArrayList<>();
        ChatModel model = prompt -> {
            prompts.add(prompt);
            return new ChatResponse(List.of(new Generation(new AssistantMessage("Test reply"))));
        };
        ChatMemoryJDBCService service = new ChatMemoryJDBCService(ChatClient.builder(model).build(), repository);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new ChatController(service)).build();

        mvc.perform(get("/api/chat/sessions"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        String id = mvc.perform(post("/api/chat/send").content("I live in Pune"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader("X-Conversation-Id");
        assertThat(id).hasSize(36);

        mvc.perform(post("/api/chat/send").param("conversationId", id).content("Where do I live?"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/chat/send").content("Another conversation"))
                .andExpect(status().isOk());

        assertThat(prompts.get(1).getInstructions()).anyMatch(message -> "I live in Pune".equals(message.getText()));
        assertThat(prompts.get(2).getInstructions()).noneMatch(message -> "I live in Pune".equals(message.getText()));
        assertThat(service.getMessages(id)).hasSize(4);

        mvc.perform(get("/api/chat/sessions/{conversationId}", id))
                .andExpect(status().isOk());
        mvc.perform(get("/api/chat/sessions/{conversationId}", "missing"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }
}
