package com.krikbuzz.simulator;

import com.krikbuzz.ai.AiCommentaryService;
import com.krikbuzz.dto.MatchDtos.BallDto;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Innings;
import com.krikbuzz.entity.MatchEntity;
import com.krikbuzz.repository.AiCommentaryRepository;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.InningsRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.service.PredictionService;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class CricketBallSimulator {

    private static final Logger log = LoggerFactory.getLogger(CricketBallSimulator.class);

    public static final List<String> TEAM_A_ROSTER = List.of(
            "R. Sharma", "S. Gill", "V. Kohli", "S. Yadav", "H. Pandya",
            "R. Pant", "R. Jadeja", "A. Patel", "K. Yadav", "J. Bumrah", "M. Siraj"
    );

    public static final List<String> TEAM_B_ROSTER = List.of(
            "T. Head", "D. Warner", "M. Marsh", "G. Maxwell", "M. Stoinis",
            "J. Inglis", "T. David", "P. Cummins", "M. Starc", "A. Zampa", "J. Hazlewood"
    );

    private static final List<String> TEAM_A_BOWLERS = List.of("J. Bumrah", "M. Siraj", "H. Pandya", "K. Yadav", "R. Jadeja", "A. Patel");
    private static final List<String> TEAM_B_BOWLERS = List.of("M. Starc", "J. Hazlewood", "P. Cummins", "A. Zampa", "G. Maxwell", "M. Stoinis");

    private static final List<String> WICKET_TYPES = List.of("CAUGHT", "BOWLED", "LBW", "CAUGHT", "CAUGHT", "RUN_OUT");

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final AiCommentaryRepository aiCommentaryRepository;
    private final PredictionService predictionService;
    private final MatchWebSocketHandler webSocketHandler;
    private final AiCommentaryService aiCommentaryService;
    private final boolean globalEnabled;

    // In-memory live crease state synced lazily from DB
    private final ConcurrentHashMap<String, CreaseState> creaseStates = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Integer> completedPauseTicks = new ConcurrentHashMap<>();

    static class CreaseState {
        int inningsNum;
        String striker;
        String nonStriker;
        String bowler;
        int nextBatterIndex;
        int lastOverNumber;
    }

    public CricketBallSimulator(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            AiCommentaryRepository aiCommentaryRepository,
            PredictionService predictionService,
            MatchWebSocketHandler webSocketHandler,
            AiCommentaryService aiCommentaryService,
            @Value("${app.simulator.enabled:true}") boolean globalEnabled
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.aiCommentaryRepository = aiCommentaryRepository;
        this.predictionService = predictionService;
        this.webSocketHandler = webSocketHandler;
        this.aiCommentaryService = aiCommentaryService;
        this.globalEnabled = globalEnabled;
    }

    @Scheduled(fixedDelayString = "${app.simulator.interval-ms:3000}", initialDelay = 2500)
    @Transactional
    public void scheduledTick() {
        if (!globalEnabled) return;
        try {
            MatchEntity demo = matchRepository.findById("demo").orElse(null);
            if (demo == null || !demo.isSimulationEnabled()) return;

            if (demo.getStatus() == MatchEntity.MatchStatus.COMPLETED) {
                int ticks = completedPauseTicks.merge("demo", 1, Integer::sum);
                // Keep demo match always-live: after ~12 seconds showing final result, start next live cycle
                if (ticks >= 4) {
                    completedPauseTicks.remove("demo");
                    resetDemoMatch("demo");
                }
                return;
            }

            if (demo.getStatus() != MatchEntity.MatchStatus.LIVE) return;
            simulateSingleBall("demo");
        } catch (Exception ex) {
            log.warn("Simulator tick error: {}", ex.getMessage());
        }
    }

    @Transactional
    public BallDto simulateSingleBall(String matchId) {
        MatchEntity match = matchRepository.findByIdForUpdate(matchId).orElse(null);
        if (match == null) return null;

        if (match.getStatus() == MatchEntity.MatchStatus.COMPLETED) {
            return null;
        }

        Innings innings = inningsRepository
                .findByMatchIdAndInningsNumber(matchId, match.getCurrentInningsNum())
                .orElseGet(() -> createInnings(match, match.getCurrentInningsNum()));

        List<String> battingRoster = innings.getInningsNumber() == 1 ? TEAM_A_ROSTER : TEAM_B_ROSTER;
        List<String> bowlingPool = innings.getInningsNumber() == 1 ? TEAM_B_BOWLERS : TEAM_A_BOWLERS;

        int overBefore = innings.getLegalBalls() / 6;
        int ballInOverBefore = innings.getLegalBalls() % 6;

        CreaseState state = getOrInitCreaseState(match, innings, battingRoster, bowlingPool, overBefore);

        // Select outcome with realistic T20 weights
        OutcomeSpec spec = pickOutcome(innings.getWickets());

        int newLegalBalls = innings.getLegalBalls() + (spec.legal ? 1 : 0);
        int ballInOverDisplay = spec.legal ? (ballInOverBefore + 1) : (ballInOverBefore == 0 ? 0 : ballInOverBefore);

        int newRuns = innings.getRuns() + spec.runsBatter + spec.runsExtras;
        int newWickets = innings.getWickets() + (spec.wicket ? 1 : 0);
        int newSeq = match.getLastSeq() + 1;

        String dismissed = spec.wicket ? state.striker : null;
        String wicketType = spec.wicket ? WICKET_TYPES.get(ThreadLocalRandom.current().nextInt(WICKET_TYPES.size())) : null;

        Ball ball = new Ball();
        ball.setMatchId(matchId);
        ball.setInningsNumber(innings.getInningsNumber());
        ball.setSeq(newSeq);
        ball.setOverNumber(overBefore);
        ball.setBallInOver(ballInOverDisplay);
        ball.setLegal(spec.legal);
        ball.setOutcome(spec.outcome);
        ball.setRunsBatter(spec.runsBatter);
        ball.setRunsExtras(spec.runsExtras);
        ball.setTotalRuns(spec.runsBatter + spec.runsExtras);
        ball.setExtraType(spec.extraType);
        ball.setWicket(spec.wicket);
        ball.setWicketType(wicketType);
        ball.setStrikerName(state.striker);
        ball.setNonStrikerName(state.nonStriker);
        ball.setBowlerName(state.bowler);
        ball.setDismissedPlayer(dismissed);
        ball.setInningsScore(newRuns);
        ball.setInningsWickets(newWickets);
        ball.setInningsLegalBalls(newLegalBalls);
        ball.setCommentaryText(aiCommentaryService.buildImmediateLine(ball));

        Ball savedBall = ballRepository.save(ball);

        // Update innings totals
        innings.setRuns(newRuns);
        innings.setWickets(newWickets);
        innings.setLegalBalls(newLegalBalls);
        if ("WD".equals(spec.extraType)) innings.setExtrasWide(innings.getExtrasWide() + 1);
        if ("NB".equals(spec.extraType)) innings.setExtrasNoBall(innings.getExtrasNoBall() + 1);

        // Update batter rotation
        if (spec.wicket && newWickets < 10) {
            state.striker = state.nextBatterIndex < battingRoster.size()
                    ? battingRoster.get(state.nextBatterIndex++)
                    : "Tailender #" + (state.nextBatterIndex++);
        } else if (spec.runsBatter % 2 == 1) {
            String tmp = state.striker;
            state.striker = state.nonStriker;
            state.nonStriker = tmp;
        }

        // Check over completion
        boolean overCompleted = spec.legal && (newLegalBalls % 6 == 0);
        if (overCompleted) {
            String tmp = state.striker;
            state.striker = state.nonStriker;
            state.nonStriker = tmp;
            int nextOverIndex = newLegalBalls / 6;
            state.bowler = bowlingPool.get(nextOverIndex % bowlingPool.size());
            state.lastOverNumber = nextOverIndex;
        }

        // Update match sequence
        match.setLastSeq(newSeq);
        if (match.getStatus() == MatchEntity.MatchStatus.UPCOMING) {
            match.setStatus(MatchEntity.MatchStatus.LIVE);
        }

        // Check innings / match completion
        int maxLegalBalls = match.getTotalOvers() * 6;
        boolean allOut = newWickets >= 10;
        boolean oversDone = newLegalBalls >= maxLegalBalls;

        if (innings.getInningsNumber() == 1 && (allOut || oversDone)) {
            innings.setCompleted(true);
            inningsRepository.save(innings);
            int target = newRuns + 1;
            match.setTargetScore(target);
            match.setCurrentInningsNum(2);
            createInnings(match, 2);
            creaseStates.remove(matchId);
        } else if (innings.getInningsNumber() == 2) {
            boolean targetReached = match.getTargetScore() != null && newRuns >= match.getTargetScore();
            if (targetReached || allOut || oversDone) {
                innings.setCompleted(true);
                inningsRepository.save(innings);
                match.setStatus(MatchEntity.MatchStatus.COMPLETED);
                if (targetReached) {
                    int wktsLeft = Math.max(0, 10 - newWickets);
                    match.setWinnerSummary(innings.getBattingTeam() + " won by " + wktsLeft + " wicket(s)");
                } else if (match.getTargetScore() != null && newRuns == match.getTargetScore() - 1) {
                    match.setWinnerSummary("Match tied!");
                } else {
                    int margin = match.getTargetScore() == null ? 0 : (match.getTargetScore() - 1 - newRuns);
                    match.setWinnerSummary(innings.getBowlingTeam() + " won by " + margin + " run(s)");
                }
                creaseStates.remove(matchId);
            } else {
                inningsRepository.save(innings);
            }
        } else {
            inningsRepository.save(innings);
        }

        matchRepository.save(match);

        BallDto dto = BallDto.from(savedBall);
        // Broadcast immediately BEFORE async AI call so score latency stays well under 1 second
        webSocketHandler.broadcastBall(dto);

        if (overCompleted) {
            predictionService.scoreOver(matchId, innings.getInningsNumber(), overBefore);
        }

        // Fire-and-forget async AI commentary strictly after transaction commits
        final Long committedBallId = savedBall.getId();
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            aiCommentaryService.generateAndSaveCommentaryAsync(committedBallId);
                        }
                    }
            );
        } else {
            aiCommentaryService.generateAndSaveCommentaryAsync(committedBallId);
        }

        return dto;
    }

    @Transactional
    public MatchEntity resetDemoMatch(String matchId) {
        MatchEntity match = matchRepository.findByIdForUpdate(matchId).orElse(null);
        if (match == null) return null;

        aiCommentaryRepository.deleteByMatchId(matchId);
        aiCommentaryRepository.flush();
        ballRepository.deleteAll(ballRepository.findByMatchIdOrderBySeqAsc(matchId));
        ballRepository.flush();
        inningsRepository.deleteAll(inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId));
        inningsRepository.flush();

        match.setCurrentInningsNum(1);
        match.setTargetScore(null);
        match.setWinnerSummary(null);
        match.setStatus(MatchEntity.MatchStatus.LIVE);
        match.setSimulationEnabled(true);
        match.setLastSeq(0);
        matchRepository.saveAndFlush(match);

        createInnings(match, 1);
        creaseStates.remove(matchId);
        completedPauseTicks.remove(matchId);

        webSocketHandler.broadcastMatchStatus(matchId, match.getStatus().name(), true, 0);
        return match;
    }

    public Map<String, Object> getSimulatorInfo(String matchId) {
        MatchEntity m = matchRepository.findById(matchId).orElse(null);
        if (m == null) return Map.of("exists", false);
        return Map.of(
                "matchId", m.getId(),
                "status", m.getStatus().name(),
                "simulationEnabled", m.isSimulationEnabled(),
                "lastSeq", m.getLastSeq(),
                "connectedClients", webSocketHandler.getConnectedClientCount(matchId)
        );
    }

    private Innings createInnings(MatchEntity match, int inningsNum) {
        Innings inn = new Innings();
        inn.setMatchId(match.getId());
        inn.setInningsNumber(inningsNum);
        if (inningsNum == 1) {
            inn.setBattingTeam(match.getTeamAName());
            inn.setBattingTeamCode(match.getTeamACode());
            inn.setBowlingTeam(match.getTeamBName());
            inn.setBowlingTeamCode(match.getTeamBCode());
        } else {
            inn.setBattingTeam(match.getTeamBName());
            inn.setBattingTeamCode(match.getTeamBCode());
            inn.setBowlingTeam(match.getTeamAName());
            inn.setBowlingTeamCode(match.getTeamACode());
        }
        return inningsRepository.save(inn);
    }

    private CreaseState getOrInitCreaseState(
            MatchEntity match, Innings innings, List<String> battingRoster, List<String> bowlingPool, int currentOver
    ) {
        CreaseState existing = creaseStates.get(match.getId());
        if (existing != null && existing.inningsNum == innings.getInningsNumber()) {
            if (existing.lastOverNumber != currentOver) {
                existing.bowler = bowlingPool.get(currentOver % bowlingPool.size());
                existing.lastOverNumber = currentOver;
            }
            return existing;
        }

        CreaseState state = new CreaseState();
        state.inningsNum = innings.getInningsNumber();
        int idx0 = Math.min(innings.getWickets(), battingRoster.size() - 2);
        int idx1 = Math.min(innings.getWickets() + 1, battingRoster.size() - 1);
        state.striker = battingRoster.get(idx0);
        state.nonStriker = battingRoster.get(idx1);
        state.nextBatterIndex = Math.min(idx1 + 1, battingRoster.size());
        state.bowler = bowlingPool.get(currentOver % bowlingPool.size());
        state.lastOverNumber = currentOver;
        creaseStates.put(match.getId(), state);
        return state;
    }

    private record OutcomeSpec(String outcome, int runsBatter, int runsExtras, boolean legal, String extraType, boolean wicket) {}

    private OutcomeSpec pickOutcome(int currentWickets) {
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (roll < 28) return new OutcomeSpec("0", 0, 0, true, null, false);
        if (roll < 58) return new OutcomeSpec("1", 1, 0, true, null, false);
        if (roll < 70) return new OutcomeSpec("2", 2, 0, true, null, false);
        if (roll < 72) return new OutcomeSpec("3", 3, 0, true, null, false);
        if (roll < 84) return new OutcomeSpec("4", 4, 0, true, null, false);
        if (roll < 90) return new OutcomeSpec("6", 6, 0, true, null, false);
        if (roll < 95 && currentWickets < 10) return new OutcomeSpec("W", 0, 0, true, null, true);
        if (roll < 98) return new OutcomeSpec("WD", 0, 1, false, "WD", false);
        int nbRuns = ThreadLocalRandom.current().nextInt(3) == 0 ? 4 : 0;
        return new OutcomeSpec("NB", nbRuns, 1, false, "NB", false);
    }
}
