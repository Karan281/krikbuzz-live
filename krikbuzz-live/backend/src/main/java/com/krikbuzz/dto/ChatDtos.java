package com.krikbuzz.dto;

import com.krikbuzz.entity.ChatMessage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public class ChatDtos {

    public record SendChatRequest(
            @NotBlank(message = "Message text cannot be empty")
            @Size(max = 500, message = "Message must be under 500 characters")
            String text
    ) {}

    public record ChatMessageDto(
            Long id,
            String matchId,
            Long userId,
            String userName,
            String userRole,
            String text,
            String moderationStatus,
            Instant createdAt
    ) {
        public static ChatMessageDto from(ChatMessage m) {
            return new ChatMessageDto(
                    m.getId(),
                    m.getMatchId(),
                    m.getUserId(),
                    m.getUserName(),
                    m.getUserRole(),
                    m.getMessageText(),
                    m.getModerationStatus(),
                    m.getCreatedAt()
            );
        }
    }
}
