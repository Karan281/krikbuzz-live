package com.krikbuzz.ai;

import com.krikbuzz.dto.AskDtos.AskResponse;
import com.krikbuzz.dto.MatchDtos.BatterStat;
import com.krikbuzz.dto.MatchDtos.BowlerStat;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Innings;
import com.krikbuzz.entity.MatchEntity;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.InningsRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.service.ScorecardBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class AskMatchService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final ScorecardBuilder scorecardBuilder;
    private final GeminiClient geminiClient;

    public AskMatchService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            ScorecardBuilder scorecardBuilder,
            GeminiClient geminiClient
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.scorecardBuilder = scorecardBuilder;
        this.geminiClient = geminiClient;
    }

    @Transactional(readOnly = true)
    public AskResponse answerQuestion(String matchId, String rawQuestion) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));

        String question = rawQuestion == null ? "" : rawQuestion.trim();
        if (question.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Question cannot be empty.");
        }

        List<Innings> allInnings = inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId);
        List<Ball> allBalls = ballRepository.findByMatchIdOrderBySeqAsc(matchId);

        if (allInnings.isEmpty() || allBalls.isEmpty()) {
            return new AskResponse(
                    "No deliveries have been recorded yet for " + match.getTitle() + ", so I cannot answer match statistics yet.",
                    "DATABASE",
                    true
            );
        }

        Innings currentInnings = allInnings.stream()
                .filter(i -> i.getInningsNumber() == match.getCurrentInningsNum())
                .findFirst()
                .orElse(allInnings.get(allInnings.size() - 1));

        List<BatterStat> allBatters = scorecardBuilder.buildBattingCard(allBalls);
        List<BowlerStat> allBowlers = scorecardBuilder.buildBowlingCard(allBalls);

        List<Ball> currentBalls = allBalls.stream()
                .filter(b -> b.getInningsNumber() == currentInnings.getInningsNumber())
                .toList();
        List<BatterStat> currentBatters = scorecardBuilder.buildBattingCard(currentBalls);
        List<BowlerStat> currentBowlers = scorecardBuilder.buildBowlingCard(currentBalls);

        BatterStat topScorer = allBatters.stream()
                .max(Comparator.comparingInt(BatterStat::runs).thenComparing(Comparator.comparingInt(BatterStat::balls).reversed()))
                .orElse(null);
        BowlerStat topBowler = allBowlers.stream()
                .max(Comparator.comparingInt(BowlerStat::wickets).thenComparing(Comparator.comparingInt(BowlerStat::runsConceded).reversed()))
                .orElse(null);

        long totalFours = allBalls.stream().filter(b -> "4".equals(b.getOutcome())).count();
        long totalSixes = allBalls.stream().filter(b -> "6".equals(b.getOutcome())).count();
        long totalExtras = allBalls.stream().mapToInt(Ball::getRunsExtras).sum();
        Ball lastBall = allBalls.get(allBalls.size() - 1);

        Integer requiredRuns = null;
        Integer ballsRemaining = null;
        Double reqRunRate = null;
        if (match.getCurrentInningsNum() == 2 && match.getTargetScore() != null) {
            requiredRuns = Math.max(0, match.getTargetScore() - currentInnings.getRuns());
            ballsRemaining = Math.max(0, (match.getTotalOvers() * 6) - currentInnings.getLegalBalls());
            reqRunRate = ballsRemaining > 0 ? Math.round((requiredRuns * 6.0 / ballsRemaining) * 100.0) / 100.0 : 0.0;
        }

        // First check if the question is answerable using available match data
        String deterministicAnswer = resolveFromVerifiedStats(
                question.toLowerCase(Locale.ROOT), match, currentInnings, allInnings,
                topScorer, topBowler, currentBatters, currentBowlers,
                totalFours, totalSixes, totalExtras, lastBall,
                requiredRuns, ballsRemaining, reqRunRate, allBalls
        );

        boolean unanswerable = isOutOfScope(question.toLowerCase(Locale.ROOT));
        if (unanswerable) {
            return new AskResponse(
                    "I can only answer questions using verified match data stored for " + match.getTitle() + " (scores, wickets, run rate, top scorer, bowlers, boundaries, overs, and required runs).",
                    "DATABASE",
                    true
            );
        }

        if (geminiClient.isConfigured()) {
            String contextSnapshot = buildVerifiedContextSnapshot(
                    match, currentInnings, allInnings, topScorer, topBowler,
                    totalFours, totalSixes, totalExtras, lastBall, requiredRuns, ballsRemaining, reqRunRate
            );
            String systemPrompt = "You are Krikbuzz Live's match data assistant. Answer ONLY using the exact verified facts in the JSON-like snapshot provided. NEVER invent, guess, or calculate player stats not present. If a requested fact is missing from the snapshot, clearly refuse and state it is not available in stored match data. Keep your answer crisp (1-2 sentences).";
            String userPrompt = "Verified Match Data:\n" + contextSnapshot + "\n\nQuestion: " + question;
            Optional<String> aiAnswer = geminiClient.generateText(systemPrompt, userPrompt);
            if (aiAnswer.isPresent()) {
                return new AskResponse(aiAnswer.get(), "GEMINI_GROUNDED", true);
            }
        }

        return new AskResponse(deterministicAnswer, "DATABASE", true);
    }

    private boolean isOutOfScope(String q) {
        List<String> unsupported = List.of(
                "weather", "ticket", "price", "wife", "age", "salary", "height",
                "birth", "president", "capital", "recipe", "movie", "song", "stock",
                "crypto", "predict winner", "who will win", "umpires name", "pitch report",
                "speed", "km/h", "kmph", "hawk eye", "ranking"
        );
        return unsupported.stream().anyMatch(q::contains);
    }

    private String resolveFromVerifiedStats(
            String q,
            MatchEntity match,
            Innings currentInnings,
            List<Innings> allInnings,
            BatterStat topScorer,
            BowlerStat topBowler,
            List<BatterStat> currentBatters,
            List<BowlerStat> currentBowlers,
            long totalFours,
            long totalSixes,
            long totalExtras,
            Ball lastBall,
            Integer requiredRuns,
            Integer ballsRemaining,
            Double reqRunRate,
            List<Ball> allBalls
    ) {
        if (q.contains("top scorer") || q.contains("highest scorer") || q.contains("most runs") || q.contains("leading run")) {
            if (topScorer == null) return "No batting stats are stored yet.";
            return String.format("%s is the top scorer with %d runs off %d balls (%d fours, %d sixes, SR %.1f).",
                    topScorer.name(), topScorer.runs(), topScorer.balls(), topScorer.fours(), topScorer.sixes(), topScorer.strikeRate());
        }
        if (q.contains("wicket") && (q.contains("who") || q.contains("most") || q.contains("top") || q.contains("best bowler") || q.contains("leading"))) {
            if (topBowler == null || topBowler.wickets() == 0) {
                return "No wickets have fallen yet in the stored match data.";
            }
            return String.format("%s is the leading wicket-taker with %d wicket(s) for %d runs in %s overs (Econ %.2f).",
                    topBowler.name(), topBowler.wickets(), topBowler.runsConceded(), topBowler.overs(), topBowler.economy());
        }
        if (q.contains("how many wickets") || q.contains("wickets fallen") || q.contains("wickets lost") || q.contains("wickets down")) {
            return String.format("%s have lost %d wicket(s) in innings %d (%d/%d in %s overs).",
                    currentInnings.getBattingTeam(), currentInnings.getWickets(), currentInnings.getInningsNumber(),
                    currentInnings.getRuns(), currentInnings.getWickets(), currentInnings.getOversFormatted());
        }
        if (q.contains("required") || q.contains("need") || q.contains("target") || q.contains("chase")) {
            if (match.getCurrentInningsNum() == 2 && match.getTargetScore() != null && requiredRuns != null && ballsRemaining != null) {
                if (requiredRuns == 0) {
                    return String.format("The target of %d has already been achieved. %s",
                            match.getTargetScore(), match.getWinnerSummary() == null ? "" : match.getWinnerSummary());
                }
                return String.format("%s need %d more run(s) from %d ball(s) to reach the target of %d (Required RR: %.2f).",
                        currentInnings.getBattingTeam(), requiredRuns, ballsRemaining, match.getTargetScore(), reqRunRate);
            }
            return String.format("This is the 1st innings (%s batting at %d/%d in %s overs), so no target or required runs exist yet.",
                    currentInnings.getBattingTeam(), currentInnings.getRuns(), currentInnings.getWickets(), currentInnings.getOversFormatted());
        }
        if (q.contains("run rate") || q.contains("crr") || q.contains("rrr")) {
            String base = String.format("The current run rate is %.2f (%s: %d/%d in %s overs).",
                    currentInnings.getRunRate(), currentInnings.getBattingTeam(),
                    currentInnings.getRuns(), currentInnings.getWickets(), currentInnings.getOversFormatted());
            if (reqRunRate != null && requiredRuns != null && requiredRuns > 0) {
                return base + String.format(" Required run rate is %.2f.", reqRunRate);
            }
            return base;
        }
        if (q.contains("six") || q.contains("6s")) {
            return String.format("There have been %d six(es) hit so far in the match.", totalSixes);
        }
        if (q.contains("four") || q.contains("4s") || q.contains("boundar")) {
            return String.format("So far there have been %d four(s) and %d six(es) (%d total boundaries).",
                    totalFours, totalSixes, totalFours + totalSixes);
        }
        if (q.contains("extra") || q.contains("wide") || q.contains("no ball") || q.contains("no-ball")) {
            int wides = allInnings.stream().mapToInt(Innings::getExtrasWide).sum();
            int nbs = allInnings.stream().mapToInt(Innings::getExtrasNoBall).sum();
            return String.format("Total extras conceded so far: %d (%d wide(s), %d no-ball(s)).", totalExtras, wides, nbs);
        }
        if (q.contains("last ball") || q.contains("recent") || q.contains("latest")) {
            return String.format("Latest delivery (%s): %s bowled to %s — outcome %s (%d run(s)). %s",
                    lastBall.getOverDisplay(), lastBall.getBowlerName(), lastBall.getStrikerName(),
                    lastBall.getOutcome(), lastBall.getTotalRuns(),
                    lastBall.getCommentaryText() == null ? "" : lastBall.getCommentaryText());
        }
        if (q.contains("batting") || q.contains("crease") || q.contains("striker") || q.contains("batter")) {
            return String.format("Currently at the crease: %s (striker) and %s (non-striker), facing %s. Team score: %d/%d (%s overs).",
                    lastBall.getStrikerName(), lastBall.getNonStrikerName(), lastBall.getBowlerName(),
                    currentInnings.getRuns(), currentInnings.getWickets(), currentInnings.getOversFormatted());
        }
        if (q.contains("score") || q.contains("status") || q.contains("over") || q.contains("summary")) {
            String summary = String.format("%s: %s are %d/%d in %s overs (RR %.2f).",
                    match.getTitle(), currentInnings.getBattingTeam(),
                    currentInnings.getRuns(), currentInnings.getWickets(), currentInnings.getOversFormatted(), currentInnings.getRunRate());
            if (requiredRuns != null && match.getTargetScore() != null) {
                summary += String.format(" Target: %d (need %d off %d balls).", match.getTargetScore(), requiredRuns, ballsRemaining);
            }
            if (topScorer != null) {
                summary += String.format(" Top scorer: %s (%d off %d).", topScorer.name(), topScorer.runs(), topScorer.balls());
            }
            return summary;
        }

        // Default grounded summary when question is match-related but general
        return String.format("Based on stored match data (%d deliveries): %s are %d/%d in %s overs (RR %.2f). Top scorer is %s (%d off %d)%s.",
                allBalls.size(),
                currentInnings.getBattingTeam(),
                currentInnings.getRuns(),
                currentInnings.getWickets(),
                currentInnings.getOversFormatted(),
                currentInnings.getRunRate(),
                topScorer != null ? topScorer.name() : "N/A",
                topScorer != null ? topScorer.runs() : 0,
                topScorer != null ? topScorer.balls() : 0,
                topBowler != null && topBowler.wickets() > 0
                        ? String.format(", leading wicket-taker is %s (%d/%d)", topBowler.name(), topBowler.wickets(), topBowler.runsConceded())
                        : ""
        );
    }

    private String buildVerifiedContextSnapshot(
            MatchEntity match,
            Innings currentInnings,
            List<Innings> allInnings,
            BatterStat topScorer,
            BowlerStat topBowler,
            long totalFours,
            long totalSixes,
            long totalExtras,
            Ball lastBall,
            Integer requiredRuns,
            Integer ballsRemaining,
            Double reqRunRate
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("match=").append(match.getTitle()).append("\n");
        sb.append("status=").append(match.getStatus().name()).append("\n");
        sb.append("currentInnings=").append(currentInnings.getInningsNumber())
                .append(" (").append(currentInnings.getBattingTeam())
                .append(" vs ").append(currentInnings.getBowlingTeam()).append(")\n");
        sb.append("score=").append(currentInnings.getRuns()).append("/").append(currentInnings.getWickets())
                .append(" in ").append(currentInnings.getOversFormatted()).append(" overs\n");
        sb.append("currentRunRate=").append(currentInnings.getRunRate()).append("\n");
        if (match.getTargetScore() != null) {
            sb.append("target=").append(match.getTargetScore()).append("\n");
            sb.append("requiredRuns=").append(requiredRuns).append("\n");
            sb.append("ballsRemaining=").append(ballsRemaining).append("\n");
            sb.append("requiredRunRate=").append(reqRunRate).append("\n");
        }
        if (topScorer != null) {
            sb.append(String.format("topScorer=%s (%d runs, %d balls, %d fours, %d sixes, SR %.1f)\n",
                    topScorer.name(), topScorer.runs(), topScorer.balls(), topScorer.fours(), topScorer.sixes(), topScorer.strikeRate()));
        }
        if (topBowler != null) {
            sb.append(String.format("topBowler=%s (%d wickets, %d runs, %s overs, econ %.2f)\n",
                    topBowler.name(), topBowler.wickets(), topBowler.runsConceded(), topBowler.overs(), topBowler.economy()));
        }
        sb.append("fours=").append(totalFours).append(", sixes=").append(totalSixes).append(", extras=").append(totalExtras).append("\n");
        sb.append(String.format("lastBall=over %s, %s to %s, outcome %s, runs %d\n",
                lastBall.getOverDisplay(), lastBall.getBowlerName(), lastBall.getStrikerName(), lastBall.getOutcome(), lastBall.getTotalRuns()));
        if (match.getWinnerSummary() != null) {
            sb.append("winnerSummary=").append(match.getWinnerSummary()).append("\n");
        }
        return sb.toString();
    }
}
