package com.krikbuzz.repository;

import com.krikbuzz.entity.LeaderboardEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaderboardRepository extends JpaRepository<LeaderboardEntry, Long> {
    Optional<LeaderboardEntry> findByMatchIdAndUserId(String matchId, Long userId);
    List<LeaderboardEntry> findByMatchIdOrderByTotalPointsDescCorrectPredictionsDescUpdatedAtAsc(String matchId);
}
