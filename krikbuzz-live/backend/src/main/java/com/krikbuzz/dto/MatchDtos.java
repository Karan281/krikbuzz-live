package com.krikbuzz.dto;

import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Innings;
import com.krikbuzz.entity.MatchEntity;

import java.time.Instant;
import java.util.List;

public class MatchDtos {

    public record InningsDto(
            int inningsNumber,
            String battingTeam,
            String battingTeamCode,
            String bowlingTeam,
            String bowlingTeamCode,
            int runs,
            int wickets,
            int legalBalls,
            String overs,
            double runRate,
            int extrasWide,
            int extrasNoBall,
            boolean completed
    ) {
        public static InningsDto from(Innings i) {
            return new InningsDto(
                    i.getInningsNumber(),
                    i.getBattingTeam(),
                    i.getBattingTeamCode(),
                    i.getBowlingTeam(),
                    i.getBowlingTeamCode(),
                    i.getRuns(),
                    i.getWickets(),
                    i.getLegalBalls(),
                    i.getOversFormatted(),
                    i.getRunRate(),
                    i.getExtrasWide(),
                    i.getExtrasNoBall(),
                    i.isCompleted()
            );
        }
    }

    public record BallDto(
            String type,
            Long id,
            String matchId,
            int innings,
            int seq,
            int over,
            int ballInOver,
            String overDisplay,
            boolean isLegal,
            String outcome,
            int runsBatter,
            int runsExtras,
            int totalRuns,
            String extraType,
            boolean isWicket,
            String wicketType,
            String striker,
            String nonStriker,
            String bowler,
            String dismissedPlayer,
            int inningsScore,
            int inningsWickets,
            int inningsLegalBalls,
            String inningsOvers,
            double runRate,
            String commentary,
            Instant createdAt
    ) {
        public static BallDto from(Ball b) {
            String overs = (b.getInningsLegalBalls() / 6) + "." + (b.getInningsLegalBalls() % 6);
            double rr = b.getInningsLegalBalls() == 0
                    ? 0.0
                    : Math.round((b.getInningsScore() * 6.0 / b.getInningsLegalBalls()) * 100.0) / 100.0;
            return new BallDto(
                    "ball",
                    b.getId(),
                    b.getMatchId(),
                    b.getInningsNumber(),
                    b.getSeq(),
                    b.getOverNumber(),
                    b.getBallInOver(),
                    b.getOverDisplay(),
                    b.isLegal(),
                    b.getOutcome(),
                    b.getRunsBatter(),
                    b.getRunsExtras(),
                    b.getTotalRuns(),
                    b.getExtraType(),
                    b.isWicket(),
                    b.getWicketType(),
                    b.getStrikerName(),
                    b.getNonStrikerName(),
                    b.getBowlerName(),
                    b.getDismissedPlayer(),
                    b.getInningsScore(),
                    b.getInningsWickets(),
                    b.getInningsLegalBalls(),
                    overs,
                    rr,
                    b.getCommentaryText(),
                    b.getCreatedAt()
            );
        }
    }

    public record BatterStat(
            String name,
            int runs,
            int balls,
            int fours,
            int sixes,
            double strikeRate,
            boolean out,
            String dismissal
    ) {}

    public record BowlerStat(
            String name,
            int legalBalls,
            String overs,
            int runsConceded,
            int wickets,
            double economy
    ) {}

    public record OverSummary(
            int innings,
            int overNumber,
            int runs,
            int wickets,
            List<String> ballBadges
    ) {}

    public record MatchSummaryDto(
            String id,
            String title,
            String seriesName,
            String venue,
            String format,
            int totalOvers,
            String teamAName,
            String teamACode,
            String teamAColor,
            String teamBName,
            String teamBCode,
            String teamBColor,
            String status,
            String tossSummary,
            int currentInningsNum,
            Integer targetScore,
            String winnerSummary,
            boolean simulationEnabled,
            int lastSeq,
            List<InningsDto> innings,
            Integer requiredRuns,
            Integer ballsRemaining,
            Double requiredRunRate,
            Instant updatedAt
    ) {
        public static MatchSummaryDto from(MatchEntity m, List<InningsDto> innings) {
            Integer requiredRuns = null;
            Integer ballsRemaining = null;
            Double requiredRunRate = null;
            if (m.getCurrentInningsNum() == 2 && m.getTargetScore() != null) {
                innings.stream()
                        .filter(i -> i.inningsNumber() == 2)
                        .findFirst()
                        .ifPresent(ignored -> {});
                InningsDto inn2 = innings.stream()
                        .filter(i -> i.inningsNumber() == 2)
                        .findFirst()
                        .orElse(null);
                if (inn2 != null) {
                    requiredRuns = Math.max(0, m.getTargetScore() - inn2.runs());
                    ballsRemaining = Math.max(0, (m.getTotalOvers() * 6) - inn2.legalBalls());
                    if (ballsRemaining > 0 && requiredRuns > 0) {
                        requiredRunRate = Math.round((requiredRuns * 6.0 / ballsRemaining) * 100.0) / 100.0;
                    } else {
                        requiredRunRate = 0.0;
                    }
                }
            }
            return new MatchSummaryDto(
                    m.getId(),
                    m.getTitle(),
                    m.getSeriesName(),
                    m.getVenue(),
                    m.getFormat(),
                    m.getTotalOvers(),
                    m.getTeamAName(),
                    m.getTeamACode(),
                    m.getTeamAColor(),
                    m.getTeamBName(),
                    m.getTeamBCode(),
                    m.getTeamBColor(),
                    m.getStatus().name(),
                    m.getTossSummary(),
                    m.getCurrentInningsNum(),
                    m.getTargetScore(),
                    m.getWinnerSummary(),
                    m.isSimulationEnabled(),
                    m.getLastSeq(),
                    innings,
                    requiredRuns,
                    ballsRemaining,
                    requiredRunRate,
                    m.getUpdatedAt()
            );
        }
    }

    public record MatchDetailDto(
            MatchSummaryDto match,
            List<BatterStat> battingCard,
            List<BowlerStat> bowlingCard,
            List<BatterStat> firstInningsBatting,
            List<BowlerStat> firstInningsBowling,
            List<OverSummary> overSummaries,
            List<BallDto> recentBalls
    ) {}

    public record BallsResponse(List<BallDto> balls) {}

    public record SimulateRequest(
            Boolean enabled,
            Boolean resetMatch,
            String status
    ) {}

    public record StatusUpdateRequest(String status) {}
}
