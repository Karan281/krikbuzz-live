package com.krikbuzz.service;

import com.krikbuzz.dto.MatchDtos.*;
import com.krikbuzz.entity.Ball;
import com.krikbuzz.entity.Innings;
import com.krikbuzz.entity.MatchEntity;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.InningsRepository;
import com.krikbuzz.repository.MatchRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final ScorecardBuilder scorecardBuilder;

    public MatchService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            ScorecardBuilder scorecardBuilder
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.scorecardBuilder = scorecardBuilder;
    }

    @Transactional(readOnly = true)
    public List<MatchSummaryDto> listMatches() {
        return matchRepository.findAll().stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public MatchSummaryDto getMatchSummary(String matchId) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));
        return toSummary(match);
    }

    @Transactional(readOnly = true)
    public MatchDetailDto getMatchDetail(String matchId) {
        MatchEntity match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));
        MatchSummaryDto summary = toSummary(match);

        List<Ball> inn1Balls = ballRepository.findByMatchIdAndInningsNumberOrderBySeqAsc(matchId, 1);
        List<Ball> currentBalls = match.getCurrentInningsNum() == 1
                ? inn1Balls
                : ballRepository.findByMatchIdAndInningsNumberOrderBySeqAsc(matchId, match.getCurrentInningsNum());

        List<Ball> allBalls = ballRepository.findByMatchIdOrderBySeqAsc(matchId);
        List<Ball> recentDesc = ballRepository.findTop30ByMatchIdOrderBySeqDesc(matchId);
        List<BallDto> recentDtos = recentDesc.stream().map(BallDto::from).toList();

        return new MatchDetailDto(
                summary,
                scorecardBuilder.buildBattingCard(currentBalls),
                scorecardBuilder.buildBowlingCard(currentBalls),
                scorecardBuilder.buildBattingCard(inn1Balls),
                scorecardBuilder.buildBowlingCard(inn1Balls),
                scorecardBuilder.buildOverSummaries(allBalls),
                recentDtos
        );
    }

    @Transactional(readOnly = true)
    public BallsResponse getBallsSince(String matchId, int sinceSeq) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId);
        }
        int safeSince = Math.max(0, sinceSeq);
        List<BallDto> balls = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, safeSince)
                .stream()
                .map(BallDto::from)
                .toList();
        return new BallsResponse(balls);
    }

    private MatchSummaryDto toSummary(MatchEntity match) {
        List<Innings> inningsList = inningsRepository.findByMatchIdOrderByInningsNumberAsc(match.getId());
        List<InningsDto> inningsDtos = inningsList == null
                ? Collections.emptyList()
                : inningsList.stream().map(InningsDto::from).toList();
        return MatchSummaryDto.from(match, inningsDtos);
    }
}
