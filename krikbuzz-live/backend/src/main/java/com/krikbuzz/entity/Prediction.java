package com.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "predictions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_predictions_user_over", columnNames = {"match_id", "user_id", "innings_number", "over_number"})
}, indexes = {
        @Index(name = "idx_predictions_scoring", columnList = "match_id, innings_number, over_number, status"),
        @Index(name = "idx_predictions_user", columnList = "user_id")
})
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "predicted_bucket", nullable = false, length = 16)
    private String predictedBucket;

    @Column(name = "actual_runs")
    private Integer actualRuns;

    @Column(name = "actual_bucket", length = 16)
    private String actualBucket;

    @Column(name = "points_awarded")
    private Integer pointsAwarded;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PredictionStatus status = PredictionStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public enum PredictionStatus {
        PENDING, SCORED
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public int getInningsNumber() { return inningsNumber; }
    public void setInningsNumber(int inningsNumber) { this.inningsNumber = inningsNumber; }
    public int getOverNumber() { return overNumber; }
    public void setOverNumber(int overNumber) { this.overNumber = overNumber; }
    public String getPredictedBucket() { return predictedBucket; }
    public void setPredictedBucket(String predictedBucket) { this.predictedBucket = predictedBucket; }
    public Integer getActualRuns() { return actualRuns; }
    public void setActualRuns(Integer actualRuns) { this.actualRuns = actualRuns; }
    public String getActualBucket() { return actualBucket; }
    public void setActualBucket(String actualBucket) { this.actualBucket = actualBucket; }
    public Integer getPointsAwarded() { return pointsAwarded; }
    public void setPointsAwarded(Integer pointsAwarded) { this.pointsAwarded = pointsAwarded; }
    public PredictionStatus getStatus() { return status; }
    public void setStatus(PredictionStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
