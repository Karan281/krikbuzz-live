package com.krikbuzz.controller;

import com.krikbuzz.dto.MatchDtos.*;
import com.krikbuzz.entity.MatchEntity;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.service.MatchService;
import com.krikbuzz.simulator.CricketBallSimulator;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;
    private final MatchRepository matchRepository;
    private final CricketBallSimulator simulator;
    private final MatchWebSocketHandler webSocketHandler;

    public MatchController(
            MatchService matchService,
            MatchRepository matchRepository,
            CricketBallSimulator simulator,
            MatchWebSocketHandler webSocketHandler
    ) {
        this.matchService = matchService;
        this.matchRepository = matchRepository;
        this.simulator = simulator;
        this.webSocketHandler = webSocketHandler;
    }

    @GetMapping
    public ResponseEntity<List<MatchSummaryDto>> listMatches() {
        return ResponseEntity.ok(matchService.listMatches());
    }

    @GetMapping("/{id}")
    public ResponseEntity<MatchDetailDto> getMatch(@PathVariable String id) {
        return ResponseEntity.ok(matchService.getMatchDetail(id));
    }

    @GetMapping("/{id}/balls")
    public ResponseEntity<BallsResponse> getBallsSince(
            @PathVariable String id,
            @RequestParam(name = "since", defaultValue = "0") int since
    ) {
        return ResponseEntity.ok(matchService.getBallsSince(id, since));
    }

    /**
     * ADMIN-only endpoint to trigger a delivery immediately, pause/resume simulation,
     * update status, or reset the demo match.
     */
    @PostMapping("/{id}/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> simulate(
            @PathVariable String id,
            @RequestBody(required = false) SimulateRequest request
    ) {
        MatchEntity match = matchRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + id));

        if (request != null && Boolean.TRUE.equals(request.resetMatch())) {
            MatchEntity reset = simulator.resetDemoMatch(id);
            return ResponseEntity.ok(Map.of(
                    "action", "reset",
                    "matchId", reset.getId(),
                    "status", reset.getStatus().name(),
                    "simulationEnabled", reset.isSimulationEnabled(),
                    "lastSeq", reset.getLastSeq()
            ));
        }

        if (request != null && (request.enabled() != null || request.status() != null)) {
            if (request.enabled() != null) {
                match.setSimulationEnabled(request.enabled());
            }
            if (request.status() != null && !request.status().isBlank()) {
                match.setStatus(MatchEntity.MatchStatus.valueOf(request.status().trim().toUpperCase()));
            }
            matchRepository.save(match);
            webSocketHandler.broadcastMatchStatus(
                    match.getId(), match.getStatus().name(), match.isSimulationEnabled(), match.getLastSeq()
            );
            return ResponseEntity.ok(Map.of(
                    "action", "updated",
                    "matchId", match.getId(),
                    "status", match.getStatus().name(),
                    "simulationEnabled", match.isSimulationEnabled(),
                    "lastSeq", match.getLastSeq()
            ));
        }

        // Default behavior: bowl one delivery immediately
        BallDto ball = simulator.simulateSingleBall(id);
        if (ball == null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "message", "Match is completed. Reset the match to simulate more deliveries."
            ));
        }
        return ResponseEntity.ok(Map.of(
                "action", "simulated_ball",
                "ball", ball
        ));
    }
}
