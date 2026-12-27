package com.krikbuzz.controller;

import com.krikbuzz.ai.AskMatchService;
import com.krikbuzz.dto.AskDtos.AskRequest;
import com.krikbuzz.dto.AskDtos.AskResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{id}")
public class AskController {

    private final AskMatchService askMatchService;

    public AskController(AskMatchService askMatchService) {
        this.askMatchService = askMatchService;
    }

    @PostMapping("/ask")
    public ResponseEntity<AskResponse> ask(
            @PathVariable String id,
            @Valid @RequestBody AskRequest request
    ) {
        return ResponseEntity.ok(askMatchService.answerQuestion(id, request.question()));
    }
}
