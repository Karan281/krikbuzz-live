package com.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "matches", indexes = {
        @Index(name = "idx_matches_status", columnList = "status")
})
public class MatchEntity {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(name = "series_name", nullable = false, length = 120)
    private String seriesName;

    @Column(nullable = false, length = 180)
    private String venue;

    @Column(nullable = false, length = 20)
    private String format = "T20";

    @Column(name = "total_overs", nullable = false)
    private int totalOvers = 20;

    @Column(name = "team_a_name", nullable = false, length = 80)
    private String teamAName;

    @Column(name = "team_a_code", nullable = false, length = 10)
    private String teamACode;

    @Column(name = "team_a_color", nullable = false, length = 20)
    private String teamAColor = "#1d4ed8";

    @Column(name = "team_b_name", nullable = false, length = 80)
    private String teamBName;

    @Column(name = "team_b_code", nullable = false, length = 10)
    private String teamBCode;

    @Column(name = "team_b_color", nullable = false, length = 20)
    private String teamBColor = "#d97706";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private MatchStatus status = MatchStatus.LIVE;

    @Column(name = "toss_summary", length = 200)
    private String tossSummary;

    @Column(name = "current_innings_num", nullable = false)
    private int currentInningsNum = 1;

    @Column(name = "target_score")
    private Integer targetScore;

    @Column(name = "winner_summary", length = 200)
    private String winnerSummary;

    @Column(name = "simulation_enabled", nullable = false)
    private boolean simulationEnabled = true;

    @Column(name = "last_seq", nullable = false)
    private int lastSeq = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public enum MatchStatus {
        UPCOMING, LIVE, PAUSED, COMPLETED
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

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSeriesName() { return seriesName; }
    public void setSeriesName(String seriesName) { this.seriesName = seriesName; }
    public String getVenue() { return venue; }
    public void setVenue(String venue) { this.venue = venue; }
    public String getFormat() { return format; }
    public void setFormat(String format) { this.format = format; }
    public int getTotalOvers() { return totalOvers; }
    public void setTotalOvers(int totalOvers) { this.totalOvers = totalOvers; }
    public String getTeamAName() { return teamAName; }
    public void setTeamAName(String teamAName) { this.teamAName = teamAName; }
    public String getTeamACode() { return teamACode; }
    public void setTeamACode(String teamACode) { this.teamACode = teamACode; }
    public String getTeamAColor() { return teamAColor; }
    public void setTeamAColor(String teamAColor) { this.teamAColor = teamAColor; }
    public String getTeamBName() { return teamBName; }
    public void setTeamBName(String teamBName) { this.teamBName = teamBName; }
    public String getTeamBCode() { return teamBCode; }
    public void setTeamBCode(String teamBCode) { this.teamBCode = teamBCode; }
    public String getTeamBColor() { return teamBColor; }
    public void setTeamBColor(String teamBColor) { this.teamBColor = teamBColor; }
    public MatchStatus getStatus() { return status; }
    public void setStatus(MatchStatus status) { this.status = status; }
    public String getTossSummary() { return tossSummary; }
    public void setTossSummary(String tossSummary) { this.tossSummary = tossSummary; }
    public int getCurrentInningsNum() { return currentInningsNum; }
    public void setCurrentInningsNum(int currentInningsNum) { this.currentInningsNum = currentInningsNum; }
    public Integer getTargetScore() { return targetScore; }
    public void setTargetScore(Integer targetScore) { this.targetScore = targetScore; }
    public String getWinnerSummary() { return winnerSummary; }
    public void setWinnerSummary(String winnerSummary) { this.winnerSummary = winnerSummary; }
    public boolean isSimulationEnabled() { return simulationEnabled; }
    public void setSimulationEnabled(boolean simulationEnabled) { this.simulationEnabled = simulationEnabled; }
    public int getLastSeq() { return lastSeq; }
    public void setLastSeq(int lastSeq) { this.lastSeq = lastSeq; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
