package com.krikbuzz.ai;

import com.krikbuzz.entity.AiCommentary;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.repository.AiCommentaryRepository;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class AiCommentaryService {

    private static final Logger log = LoggerFactory.getLogger(AiCommentaryService.class);

    private final GeminiClient geminiClient;
    private final AiCommentaryRepository aiCommentaryRepository;
    private final BallRepository ballRepository;
    private final MatchWebSocketHandler webSocketHandler;

    public AiCommentaryService(
            GeminiClient geminiClient,
            AiCommentaryRepository aiCommentaryRepository,
            BallRepository ballRepository,
            MatchWebSocketHandler webSocketHandler
    ) {
        this.geminiClient = geminiClient;
        this.aiCommentaryRepository = aiCommentaryRepository;
        this.ballRepository = ballRepository;
        this.webSocketHandler = webSocketHandler;
    }

    /**
     * Generates concise one-line commentary asynchronously after a ball has already been
     * persisted and broadcast over WebSocket, so slow AI responses never delay live scores.
     */
    @Async("aiExecutor")
    @Transactional
    public void generateAndSaveCommentaryAsync(Long ballId) {
        try {
            Optional<Ball> optBall = ballRepository.findById(ballId);
            if (optBall.isEmpty()) return;
            Ball ball = optBall.get();
            if (aiCommentaryRepository.findByBallId(ballId).isPresent()) return;

            String source = "DETERMINISTIC";
            String line = null;

            if (geminiClient.isConfigured()) {
                String systemPrompt = "You are a concise cricket commentator. Write exactly ONE vivid sentence (max 22 words) describing only the ball data provided. Do NOT invent any unprovided statistics, speed, distance, or player history.";
                String userPrompt = String.format(
                        "Over %s, Bowler: %s, Striker: %s, Outcome: %s, Runs: %d (batter %d, extras %d %s), Wicket: %s (%s), Score now: %d/%d.",
                        ball.getOverDisplay(),
                        ball.getBowlerName(),
                        ball.getStrikerName(),
                        ball.getOutcome(),
                        ball.getTotalRuns(),
                        ball.getRunsBatter(),
                        ball.getRunsExtras(),
                        ball.getExtraType() == null ? "none" : ball.getExtraType(),
                        ball.isWicket(),
                        ball.getWicketType() == null ? "none" : ball.getWicketType(),
                        ball.getInningsScore(),
                        ball.getInningsWickets()
                );
                Optional<String> aiText = geminiClient.generateText(systemPrompt, userPrompt);
                if (aiText.isPresent()) {
                    line = sanitizeOneLine(aiText.get());
                    source = "GEMINI";
                }
            }

            if (line == null || line.isBlank()) {
                line = buildGroundedLine(ball);
            }

            AiCommentary record = new AiCommentary();
            record.setMatchId(ball.getMatchId());
            record.setBallId(ball.getId());
            record.setBallSeq(ball.getSeq());
            record.setCommentaryLine(line);
            record.setSource(source);
            aiCommentaryRepository.save(record);

            ball.setCommentaryText(line);
            ballRepository.save(ball);

            webSocketHandler.broadcastCommentaryUpdate(ball.getMatchId(), ball.getSeq(), line, source);
        } catch (Exception ex) {
            log.warn("Async AI commentary failed for ballId={}: {}", ballId, ex.getMessage());
        }
    }

    public String buildImmediateLine(Ball ball) {
        return buildGroundedLine(ball);
    }

    private String sanitizeOneLine(String text) {
        String cleaned = text.replace("\n", " ").replace("\r", " ").trim();
        return cleaned.length() > 380 ? cleaned.substring(0, 380) : cleaned;
    }

    private String buildGroundedLine(Ball ball) {
        String bowler = ball.getBowlerName();
        String striker = ball.getStrikerName();
        int idx = ThreadLocalRandom.current().nextInt(3);

        if (ball.isWicket()) {
            String type = ball.getWicketType() == null ? "out" : ball.getWicketType().toLowerCase();
            return switch (idx) {
                case 0 -> bowler + " strikes! " + striker + " is " + type + ", team now " + ball.getInningsScore() + "/" + ball.getInningsWickets() + ".";
                case 1 -> "Big breakthrough for " + bowler + " — " + striker + " dismissed (" + type + ")!";
                default -> "Wicket! " + striker + " departs " + type + " off " + bowler + " at " + ball.getOverDisplay() + ".";
            };
        }
        return switch (ball.getOutcome()) {
            case "6" -> switch (idx) {
                case 0 -> "Massive six! " + striker + " launches " + bowler + " cleanly over the rope.";
                case 1 -> striker + " sends " + bowler + " into the stands for 6! Score moves to " + ball.getInningsScore() + "/" + ball.getInningsWickets() + ".";
                default -> "Clean strike from " + striker + " off " + bowler + ", all the way for six!";
            };
            case "4" -> switch (idx) {
                case 0 -> "Crisp boundary! " + striker + " punches " + bowler + " away for 4.";
                case 1 -> "Threaded through the gap — four runs for " + striker + " off " + bowler + ".";
                default -> striker + " finds the fence with confidence off " + bowler + " for 4.";
            };
            case "WD" -> "Wide down the line from " + bowler + ", extra run added to the total.";
            case "NB" -> "No-ball called against " + bowler + " — " + ball.getTotalRuns() + " run(s) added and free ball to come.";
            case "0" -> switch (idx) {
                case 0 -> "Tight delivery from " + bowler + ", " + striker + " defends solidly. Dot ball.";
                case 1 -> "No run there — good control by " + bowler + " to keep " + striker + " quiet.";
                default -> striker + " plays it straight to the fielder off " + bowler + ", dot ball.";
            };
            case "1" -> striker + " rotates the strike off " + bowler + " with a quick single.";
            case "2" -> striker + " pushes into space off " + bowler + " and hurries back for two.";
            case "3" -> "Great running between the wickets — three runs for " + striker + " off " + bowler + ".";
            default -> bowler + " to " + striker + ": " + ball.getTotalRuns() + " run(s), score now " + ball.getInningsScore() + "/" + ball.getInningsWickets() + ".";
        };
    }
}
