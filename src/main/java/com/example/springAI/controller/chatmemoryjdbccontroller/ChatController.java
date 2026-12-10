package com.example.springAI.controller.chatmemoryjdbccontroller;

import com.example.springAI.service.ChatMemoryJDBCService;
import org.springframework.ai.chat.messages.Message;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatMemoryJDBCService chatService;

    public ChatController(ChatMemoryJDBCService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/send")
    public ResponseEntity<String> chat(@RequestParam(required = false) String conversationId,
                                       @RequestBody String request) {
        String id = conversationId == null ? UUID.randomUUID().toString() : conversationId;
        validateConversationId(id);
        return ResponseEntity.ok()
                .header("X-Conversation-Id", id)
                .body(chatService.chat(id, request));
    }

    @GetMapping("/sessions")
    public List<String> listConversationIds() {
        return chatService.listConversationIds();
    }

    @GetMapping("/sessions/{conversationId}")
    public List<Message> getMessages(@PathVariable String conversationId) {
        validateConversationId(conversationId);
        return chatService.getMessages(conversationId);
    }

    private void validateConversationId(String conversationId) {
        if (conversationId.isBlank() || conversationId.length() > 36) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Conversation ID must contain 1 to 36 characters and cannot be blank");
        }
    }
}
