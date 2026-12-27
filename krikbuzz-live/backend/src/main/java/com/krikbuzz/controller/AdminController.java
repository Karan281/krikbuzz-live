package com.krikbuzz.controller;

import com.krikbuzz.ai.GeminiClient;
import com.krikbuzz.dto.AuthDtos.UserSummary;
import com.krikbuzz.dto.ChatDtos.ChatMessageDto;
import com.krikbuzz.dto.MatchDtos.StatusUpdateRequest;
import com.krikbuzz.entity.MatchEntity;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.ChatMessageRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.service.ChatService;
import com.krikbuzz.service.MatchService;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final MatchService matchService;
    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatService chatService;
    private final MatchWebSocketHandler webSocketHandler;
    private final GeminiClient geminiClient;

    public AdminController(
            MatchService matchService,
            MatchRepository matchRepository,
            UserRepository userRepository,
            ChatMessageRepository chatMessageRepository,
            ChatService chatService,
            MatchWebSocketHandler webSocketHandler,
            GeminiClient geminiClient
    ) {
        this.matchService = matchService;
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.chatService = chatService;
        this.webSocketHandler = webSocketHandler;
        this.geminiClient = geminiClient;
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> overview() {
        List<UserSummary> users = userRepository.findAll().stream().map(UserSummary::from).toList();
        List<ChatMessageDto> chats = chatMessageRepository.findTop100ByOrderByCreatedAtDesc()
                .stream()
                .map(ChatMessageDto::from)
                .toList();

        return ResponseEntity.ok(Map.of(
                "matches", matchService.listMatches(),
                "users", users,
                "recentChats", chats,
                "connectedWebSockets", webSocketHandler.getTotalConnectedClients(),
                "geminiConfigured", geminiClient.isConfigured()
        ));
    }

    @PatchMapping("/matches/{id}/status")
    public ResponseEntity<Map<String, Object>> updateStatus(
            @PathVariable String id,
            @RequestBody StatusUpdateRequest request
    ) {
        MatchEntity match = matchRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + id));
        if (request.status() == null || request.status().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Status is required.");
        }
        MatchEntity.MatchStatus newStatus;
        try {
            newStatus = MatchEntity.MatchStatus.valueOf(request.status().trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status. Use UPCOMING, LIVE, PAUSED, or COMPLETED.");
        }
        match.setStatus(newStatus);
        if (newStatus == MatchEntity.MatchStatus.PAUSED || newStatus == MatchEntity.MatchStatus.COMPLETED) {
            match.setSimulationEnabled(false);
        } else if (newStatus == MatchEntity.MatchStatus.LIVE) {
            match.setSimulationEnabled(true);
        }
        matchRepository.save(match);
        webSocketHandler.broadcastMatchStatus(
                match.getId(), match.getStatus().name(), match.isSimulationEnabled(), match.getLastSeq()
        );
        return ResponseEntity.ok(Map.of(
                "matchId", match.getId(),
                "status", match.getStatus().name(),
                "simulationEnabled", match.isSimulationEnabled()
        ));
    }

    @DeleteMapping("/chat/{messageId}")
    public ResponseEntity<Map<String, Object>> deleteChat(@PathVariable Long messageId) {
        chatService.deleteMessage(messageId);
        return ResponseEntity.ok(Map.of("deleted", true, "id", messageId));
    }
}
