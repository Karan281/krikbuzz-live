package com.krikbuzz.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.dto.ChatDtos.ChatMessageDto;
import com.krikbuzz.dto.MatchDtos.BallDto;
import com.krikbuzz.dto.PredictionDtos.LeaderboardRowDto;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.repository.BallRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(MatchWebSocketHandler.class);

    private final BallRepository ballRepository;
    private final ObjectMapper objectMapper;

    // matchId -> set of connected session states
    private final ConcurrentHashMap<String, CopyOnWriteArraySet<SessionState>> matchSessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, SessionState> sessionById = new ConcurrentHashMap<>();

    public MatchWebSocketHandler(BallRepository ballRepository, ObjectMapper objectMapper) {
        this.ballRepository = ballRepository;
        this.objectMapper = objectMapper;
    }

    static class SessionState {
        final WebSocketSession session;
        final String matchId;
        final Object sendLock = new Object();
        int lastDeliveredSeq;
        boolean replayDone = false;
        final List<BallDto> pendingLiveBalls = new ArrayList<>();

        SessionState(WebSocketSession session, String matchId, int sinceSeq) {
            this.session = session;
            this.matchId = matchId;
            this.lastDeliveredSeq = sinceSeq;
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        URI uri = session.getUri();
        String matchId = "demo";
        int since = 0;

        if (uri != null) {
            var params = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
            String mParam = params.getFirst("matchId");
            if (mParam != null && !mParam.isBlank()) {
                matchId = mParam.trim();
            }
            String sParam = params.getFirst("since");
            if (sParam != null && !sParam.isBlank()) {
                try {
                    since = Math.max(0, Integer.parseInt(sParam.trim()));
                } catch (NumberFormatException ignored) {
                    since = 0;
                }
            }
        }

        SessionState state = new SessionState(session, matchId, since);
        sessionById.put(session.getId(), state);
        matchSessions.computeIfAbsent(matchId, k -> new CopyOnWriteArraySet<>()).add(state);

        // Replay all missed balls strictly in sequence order before flushing any queued live balls
        try {
            List<Ball> missed = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, since);
            String replayPayload;
            synchronized (state.sendLock) {
                for (Ball b : missed) {
                    BallDto dto = BallDto.from(b);
                    if (dto.seq() > state.lastDeliveredSeq) {
                        sendRawLocked(state, objectMapper.writeValueAsString(dto));
                        state.lastDeliveredSeq = dto.seq();
                    }
                }
                // Drain any live deliveries that arrived during DB replay, keeping strict seq order
                state.pendingLiveBalls.sort(Comparator.comparingInt(BallDto::seq));
                for (BallDto live : state.pendingLiveBalls) {
                    if (live.seq() > state.lastDeliveredSeq) {
                        sendRawLocked(state, objectMapper.writeValueAsString(live));
                        state.lastDeliveredSeq = live.seq();
                    }
                }
                state.pendingLiveBalls.clear();
                state.replayDone = true;

                replayPayload = objectMapper.writeValueAsString(Map.of(
                        "type", "connected",
                        "matchId", matchId,
                        "replayedCount", missed.size(),
                        "lastSeq", state.lastDeliveredSeq
                ));
                sendRawLocked(state, replayPayload);
            }
            log.debug("WebSocket connected session={} matchId={} since={} replayed={}",
                    session.getId(), matchId, since, missed.size());
        } catch (Exception ex) {
            log.warn("Failed to replay missed balls for session {}: {}", session.getId(), ex.getMessage());
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        if ("ping".equalsIgnoreCase(message.getPayload())) {
            SessionState state = sessionById.get(session.getId());
            if (state != null) {
                synchronized (state.sendLock) {
                    sendRawLocked(state, "{\"type\":\"pong\"}");
                }
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        removeSession(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        removeSession(session.getId());
    }

    private void removeSession(String sessionId) {
        SessionState state = sessionById.remove(sessionId);
        if (state != null) {
            CopyOnWriteArraySet<SessionState> set = matchSessions.get(state.matchId);
            if (set != null) {
                set.remove(state);
            }
        }
    }

    public void broadcastBall(BallDto ball) {
        CopyOnWriteArraySet<SessionState> sessions = matchSessions.get(ball.matchId());
        if (sessions == null || sessions.isEmpty()) return;

        String json;
        try {
            json = objectMapper.writeValueAsString(ball);
        } catch (Exception ex) {
            log.error("Failed to serialize ball seq={}: {}", ball.seq(), ex.getMessage());
            return;
        }

        for (SessionState state : sessions) {
            if (!state.session.isOpen()) {
                removeSession(state.session.getId());
                continue;
            }
            synchronized (state.sendLock) {
                if (!state.replayDone) {
                    state.pendingLiveBalls.add(ball);
                    continue;
                }
                if (ball.seq() > state.lastDeliveredSeq) {
                    sendRawLocked(state, json);
                    state.lastDeliveredSeq = ball.seq();
                }
            }
        }
    }

    public void broadcastCommentaryUpdate(String matchId, int ballSeq, String commentary, String source) {
        broadcastGeneric(matchId, Map.of(
                "type", "commentary",
                "matchId", matchId,
                "seq", ballSeq,
                "commentary", commentary,
                "source", source
        ));
    }

    public void broadcastChat(ChatMessageDto chat) {
        broadcastGeneric(chat.matchId(), Map.of(
                "type", "chat",
                "message", chat
        ));
    }

    public void broadcastLeaderboard(String matchId, List<LeaderboardRowDto> leaderboard) {
        broadcastGeneric(matchId, Map.of(
                "type", "leaderboard",
                "matchId", matchId,
                "leaderboard", leaderboard
        ));
    }

    public void broadcastMatchStatus(String matchId, String status, boolean simulationEnabled, int lastSeq) {
        broadcastGeneric(matchId, Map.of(
                "type", "match_status",
                "matchId", matchId,
                "status", status,
                "simulationEnabled", simulationEnabled,
                "lastSeq", lastSeq
        ));
    }

    private void broadcastGeneric(String matchId, Map<String, Object> payload) {
        CopyOnWriteArraySet<SessionState> sessions = matchSessions.get(matchId);
        if (sessions == null || sessions.isEmpty()) return;

        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            log.error("Failed to serialize ws event: {}", ex.getMessage());
            return;
        }

        for (SessionState state : sessions) {
            if (!state.session.isOpen()) {
                removeSession(state.session.getId());
                continue;
            }
            synchronized (state.sendLock) {
                sendRawLocked(state, json);
            }
        }
    }

    private void sendRawLocked(SessionState state, String json) {
        if (!state.session.isOpen()) return;
        try {
            state.session.sendMessage(new TextMessage(json));
        } catch (IOException ex) {
            log.debug("Closing broken WebSocket session {}: {}", state.session.getId(), ex.getMessage());
            removeSession(state.session.getId());
        }
    }

    public int getConnectedClientCount(String matchId) {
        CopyOnWriteArraySet<SessionState> set = matchSessions.get(matchId);
        return set == null ? 0 : set.size();
    }

    public int getTotalConnectedClients() {
        return sessionById.size();
    }
}
