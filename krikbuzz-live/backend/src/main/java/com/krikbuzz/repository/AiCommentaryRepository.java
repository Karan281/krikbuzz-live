package com.krikbuzz.repository;

import com.krikbuzz.entity.AiCommentary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AiCommentaryRepository extends JpaRepository<AiCommentary, Long> {
    Optional<AiCommentary> findByBallId(Long ballId);
    List<AiCommentary> findByMatchIdOrderByBallSeqDesc(String matchId);
    void deleteByMatchId(String matchId);
}
