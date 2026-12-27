package com.krikbuzz.repository;

import com.krikbuzz.entity.Ball;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, Long> {
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, int seq);
    List<Ball> findByMatchIdOrderBySeqAsc(String matchId);
    List<Ball> findByMatchIdOrderBySeqDesc(String matchId);
    List<Ball> findTop30ByMatchIdOrderBySeqDesc(String matchId);
    List<Ball> findByMatchIdAndInningsNumberOrderBySeqAsc(String matchId, int inningsNumber);
    List<Ball> findByMatchIdAndInningsNumberAndOverNumberOrderBySeqAsc(String matchId, int inningsNumber, int overNumber);
    Optional<Ball> findTopByMatchIdOrderBySeqDesc(String matchId);
    long countByMatchIdAndInningsNumberAndLegalTrue(String matchId, int inningsNumber);
}
