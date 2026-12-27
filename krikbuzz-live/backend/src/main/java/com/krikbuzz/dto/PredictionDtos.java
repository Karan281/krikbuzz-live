package com.krikbuzz.dto;

import com.krikbuzz.entity.Prediction;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;

public class PredictionDtos {

    public record CreatePredictionRequest(
            @NotNull(message = "Innings number is required")
            @Min(value = 1, message = "Innings must be 1 or 2")
            Integer innings,

            @NotNull(message = "Over number is required")
            @Min(value = 0, message = "Over number must be >= 0")
            Integer over,

            @NotBlank(message = "Prediction bucket is required")
            @Pattern(regexp = "^(0-5|6-10|11\\+)$", message = "Bucket must be one of: 0-5, 6-10, 11+")
            String bucket
    ) {}

    public record PredictionDto(
            Long id,
            String matchId,
            Long userId,
            int innings,
            int over,
            String bucket,
            Integer actualRuns,
            String actualBucket,
            Integer pointsAwarded,
            String status,
            Instant createdAt
    ) {
        public static PredictionDto from(Prediction p) {
            return new PredictionDto(
                    p.getId(),
                    p.getMatchId(),
                    p.getUserId(),
                    p.getInningsNumber(),
                    p.getOverNumber(),
                    p.getPredictedBucket(),
                    p.getActualRuns(),
                    p.getActualBucket(),
                    p.getPointsAwarded(),
                    p.getStatus().name(),
                    p.getCreatedAt()
            );
        }
    }

    public record LeaderboardRowDto(
            int rank,
            Long userId,
            String userName,
            int totalPoints,
            int correctPredictions,
            int adjacentPredictions,
            int totalPredictions
    ) {}
}
