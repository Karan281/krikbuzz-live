package com.krikbuzz.service;

import com.krikbuzz.dto.PredictionDtos.CreatePredictionRequest;
import com.krikbuzz.dto.PredictionDtos.LeaderboardRowDto;
import com.krikbuzz.dto.PredictionDtos.PredictionDto;
import com.krikbuzz.entity.*;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.*;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class PredictionService {

    private final PredictionRepository predictionRepository;
    private final LeaderboardRepository leaderboardRepository;
    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final UserRepository userRepository;
    private final MatchWebSocketHandler webSocketHandler;

    public PredictionService(
            PredictionRepository predictionRepository,
            LeaderboardRepository leaderboardRepository,
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            UserRepository userRepository,
            MatchWebSocketHandler webSocketHandler
    ) {
        this.predictionRepository = predictionRepository;
        this.leaderboardRepository = leaderboardRepository;
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.userRepository = userRepository;
        this.webSocketHandler = webSocketHandler;
    }

    @Transactional
    public PredictionDto submitPrediction(String matchId, Long userId, CreatePredictionRequest request) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));

        if (match.getStatus() == MatchEntity.MatchStatus.COMPLETED) {
            throw new ApiException(HttpStatus.CONFLICT, "Match is already completed. Predictions are closed.");
        }

        int inningsNum = request.innings();
        int targetOver = request.over();

        if (inningsNum < match.getCurrentInningsNum()) {
            throw new ApiException(HttpStatus.CONFLICT, "Innings " + inningsNum + " is already finished.");
        }
        if (targetOver >= match.getTotalOvers()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Over number must be less than total overs (" + match.getTotalOvers() + ").");
        }

        // Lock prediction once the target over has already started (any ball bowled in that over)
        if (inningsNum == match.getCurrentInningsNum()) {
            Innings current = inningsRepository.findByMatchIdAndInningsNumber(matchId, inningsNum)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Innings not found."));
            int currentOverIndex = current.getLegalBalls() / 6;
            int legalBallsInCurrentOver = current.getLegalBalls() % 6;
            List<Ball> existingOverBalls = ballRepository
                    .findByMatchIdAndInningsNumberAndOverNumberOrderBySeqAsc(matchId, inningsNum, targetOver);

            if (targetOver < currentOverIndex) {
                throw new ApiException(HttpStatus.CONFLICT, "Over " + (targetOver + 1) + " has already ended. Predictions are locked.");
            }
            if (targetOver == currentOverIndex && (legalBallsInCurrentOver > 0 || !existingOverBalls.isEmpty())) {
                throw new ApiException(HttpStatus.CONFLICT, "Over " + (targetOver + 1) + " has already started. Predictions are locked for this over.");
            }
        }

        if (predictionRepository.findByMatchIdAndUserIdAndInningsNumberAndOverNumber(matchId, userId, inningsNum, targetOver).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "You already submitted a prediction for innings " + inningsNum + ", over " + (targetOver + 1) + ".");
        }

        Prediction prediction = new Prediction();
        prediction.setMatchId(matchId);
        prediction.setUserId(userId);
        prediction.setInningsNumber(inningsNum);
        prediction.setOverNumber(targetOver);
        prediction.setPredictedBucket(request.bucket());
        prediction.setStatus(Prediction.PredictionStatus.PENDING);

        try {
            Prediction saved = predictionRepository.save(prediction);
            return PredictionDto.from(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "Duplicate prediction for this over is not allowed.");
        }
    }

    /**
     * Transactionally scores all pending predictions for a completed over and updates leaderboard.
     */
    @Transactional
    public void scoreOver(String matchId, int inningsNumber, int completedOverNumber) {
        List<Prediction> pending = predictionRepository
                .findByMatchIdAndInningsNumberAndOverNumberAndStatus(
                        matchId, inningsNumber, completedOverNumber, Prediction.PredictionStatus.PENDING);
        if (pending.isEmpty()) {
            return;
        }

        List<Ball> overBalls = ballRepository
                .findByMatchIdAndInningsNumberAndOverNumberOrderBySeqAsc(matchId, inningsNumber, completedOverNumber);
        int actualRuns = overBalls.stream().mapToInt(Ball::getTotalRuns).sum();
        String actualBucket = bucketForRuns(actualRuns);

        for (Prediction p : pending) {
            int points = calculatePoints(p.getPredictedBucket(), actualBucket);
            p.setActualRuns(actualRuns);
            p.setActualBucket(actualBucket);
            p.setPointsAwarded(points);
            p.setStatus(Prediction.PredictionStatus.SCORED);
            predictionRepository.save(p);

            LeaderboardEntry entry = leaderboardRepository
                    .findByMatchIdAndUserId(matchId, p.getUserId())
                    .orElseGet(() -> {
                        LeaderboardEntry le = new LeaderboardEntry();
                        le.setMatchId(matchId);
                        le.setUserId(p.getUserId());
                        return le;
                    });
            entry.setTotalPoints(entry.getTotalPoints() + points);
            entry.setTotalPredictions(entry.getTotalPredictions() + 1);
            if (points == 10) entry.setCorrectPredictions(entry.getCorrectPredictions() + 1);
            else if (points == 3) entry.setAdjacentPredictions(entry.getAdjacentPredictions() + 1);
            leaderboardRepository.save(entry);
        }

        List<LeaderboardRowDto> updated = getLeaderboard(matchId);
        webSocketHandler.broadcastLeaderboard(matchId, updated);
    }

    public static String bucketForRuns(int runs) {
        if (runs <= 5) return "0-5";
        if (runs <= 10) return "6-10";
        return "11+";
    }

    public static int calculatePoints(String predictedBucket, String actualBucket) {
        if (predictedBucket.equals(actualBucket)) return 10;
        int pIdx = bucketIndex(predictedBucket);
        int aIdx = bucketIndex(actualBucket);
        if (Math.abs(pIdx - aIdx) == 1) return 3;
        return 0;
    }

    private static int bucketIndex(String bucket) {
        return switch (bucket) {
            case "0-5" -> 0;
            case "6-10" -> 1;
            case "11+" -> 2;
            default -> -10;
        };
    }

    @Transactional(readOnly = true)
    public List<PredictionDto> getUserPredictions(String matchId, Long userId) {
        return predictionRepository.findByMatchIdAndUserIdOrderByInningsNumberDescOverNumberDesc(matchId, userId)
                .stream()
                .map(PredictionDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeaderboardRowDto> getLeaderboard(String matchId) {
        List<LeaderboardEntry> entries = leaderboardRepository
                .findByMatchIdOrderByTotalPointsDescCorrectPredictionsDescUpdatedAtAsc(matchId);
        if (entries.isEmpty()) return Collections.emptyList();

        List<Long> userIds = entries.stream().map(LeaderboardEntry::getUserId).toList();
        Map<Long, String> namesById = new HashMap<>();
        userRepository.findAllById(userIds).forEach(u -> namesById.put(u.getId(), u.getName()));

        List<LeaderboardRowDto> rows = new ArrayList<>();
        int rank = 1;
        for (LeaderboardEntry e : entries) {
            rows.add(new LeaderboardRowDto(
                    rank++,
                    e.getUserId(),
                    namesById.getOrDefault(e.getUserId(), "Fan #" + e.getUserId()),
                    e.getTotalPoints(),
                    e.getCorrectPredictions(),
                    e.getAdjacentPredictions(),
                    e.getTotalPredictions()
            ));
        }
        return rows;
    }
}
