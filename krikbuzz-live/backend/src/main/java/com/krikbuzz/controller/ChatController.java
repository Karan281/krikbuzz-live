package com.krikbuzz.controller;

import com.krikbuzz.dto.ChatDtos.ChatMessageDto;
import com.krikbuzz.dto.ChatDtos.SendChatRequest;
import com.krikbuzz.security.AuthenticatedUser;
import com.krikbuzz.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{id}/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping
    public ResponseEntity<List<ChatMessageDto>> listMessages(@PathVariable String id) {
        return ResponseEntity.ok(chatService.getRecentMessages(id));
    }

    @PostMapping
    public ResponseEntity<ChatMessageDto> sendMessage(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody SendChatRequest request
    ) {
        ChatMessageDto saved = chatService.postMessage(id, user, request.text());
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
}
