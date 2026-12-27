package com.krikbuzz.service;

import com.krikbuzz.ai.AiModerationService;
import com.krikbuzz.dto.ChatDtos.ChatMessageDto;
import com.krikbuzz.entity.ChatMessage;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.ChatMessageRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.security.AuthenticatedUser;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ChatService {

    private static final int MAX_MESSAGES_PER_WINDOW = 5;
    private static final long WINDOW_MS = 10_000L;

    private final ChatMessageRepository chatMessageRepository;
    private final MatchRepository matchRepository;
    private final AiModerationService moderationService;
    private final MatchWebSocketHandler webSocketHandler;

    // userId -> timestamps of recent messages within sliding 10-second window
    private final ConcurrentHashMap<Long, Deque<Long>> rateWindows = new ConcurrentHashMap<>();

    public ChatService(
            ChatMessageRepository chatMessageRepository,
            MatchRepository matchRepository,
            AiModerationService moderationService,
            MatchWebSocketHandler webSocketHandler
    ) {
        this.chatMessageRepository = chatMessageRepository;
        this.matchRepository = matchRepository;
        this.moderationService = moderationService;
        this.webSocketHandler = webSocketHandler;
    }

    @Transactional
    public ChatMessageDto postMessage(String matchId, AuthenticatedUser user, String rawText) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId);
        }

        // Enforce max 5 messages per 10 seconds per user
        checkRateLimit(user.userId());

        String text = rawText == null ? "" : rawText.trim();
        var decision = moderationService.moderate(text);
        if (!decision.allowed()) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, decision.reason());
        }

        recordAcceptedMessage(user.userId());

        ChatMessage message = new ChatMessage();
        message.setMatchId(matchId);
        message.setUserId(user.userId());
        message.setUserName(user.name());
        message.setUserRole(user.role());
        message.setMessageText(text);
        message.setModerationStatus("APPROVED");
        ChatMessage saved = chatMessageRepository.save(message);

        ChatMessageDto dto = ChatMessageDto.from(saved);
        webSocketHandler.broadcastChat(dto);
        return dto;
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getRecentMessages(String matchId) {
        List<ChatMessage> desc = chatMessageRepository
                .findTop100ByMatchIdAndModerationStatusOrderByCreatedAtDesc(matchId, "APPROVED");
        List<ChatMessage> asc = new ArrayList<>(desc);
        Collections.reverse(asc);
        return asc.stream().map(ChatMessageDto::from).toList();
    }

    @Transactional
    public void deleteMessage(Long messageId) {
        if (!chatMessageRepository.existsById(messageId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Chat message not found.");
        }
        chatMessageRepository.deleteById(messageId);
    }

    private void checkRateLimit(Long userId) {
        long now = System.currentTimeMillis();
        Deque<Long> deque = rateWindows.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && now - deque.peekFirst() > WINDOW_MS) {
                deque.pollFirst();
            }
            if (deque.size() >= MAX_MESSAGES_PER_WINDOW) {
                throw new ApiException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Rate limit exceeded: maximum 5 messages per 10 seconds."
                );
            }
        }
    }

    private void recordAcceptedMessage(Long userId) {
        long now = System.currentTimeMillis();
        Deque<Long> deque = rateWindows.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (deque) {
            deque.addLast(now);
        }
    }
}
