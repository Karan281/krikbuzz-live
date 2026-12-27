package com.krikbuzz.controller;

import com.krikbuzz.dto.PredictionDtos.CreatePredictionRequest;
import com.krikbuzz.dto.PredictionDtos.LeaderboardRowDto;
import com.krikbuzz.dto.PredictionDtos.PredictionDto;
import com.krikbuzz.security.AuthenticatedUser;
import com.krikbuzz.service.PredictionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{id}")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @PostMapping("/predictions")
    public ResponseEntity<PredictionDto> createPrediction(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CreatePredictionRequest request
    ) {
        PredictionDto created = predictionService.submitPrediction(id, user.userId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/predictions/me")
    public ResponseEntity<List<PredictionDto>> myPredictions(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(predictionService.getUserPredictions(id, user.userId()));
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<List<LeaderboardRowDto>> leaderboard(@PathVariable String id) {
        return ResponseEntity.ok(predictionService.getLeaderboard(id));
    }
}
