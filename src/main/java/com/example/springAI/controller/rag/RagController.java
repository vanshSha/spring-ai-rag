package com.example.springAI.controller.rag;

import com.example.springAI.service.RagService;
import org.springframework.ai.document.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rag")
@Profile("rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/samples")
    public Map<String, Integer> loadSamples() {
        return Map.of("loaded", ragService.loadSamples());
    }

    @GetMapping("/search")
    public List<Document> search(@RequestParam String query) {
        if (query.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Query must not be blank");
        }
        return ragService.search(query);
    }

    @GetMapping("/ask")
    public String ask(@RequestParam String question) {
        if (question.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question must not be blank");
        }
        return ragService.ask(question);
    }
}
