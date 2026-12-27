package com.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "innings", uniqueConstraints = {
        @UniqueConstraint(name = "uk_innings_match_num", columnNames = {"match_id", "innings_number"})
}, indexes = {
        @Index(name = "idx_innings_match", columnList = "match_id")
})
public class Innings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "batting_team", nullable = false, length = 80)
    private String battingTeam;

    @Column(name = "batting_team_code", nullable = false, length = 10)
    private String battingTeamCode;

    @Column(name = "bowling_team", nullable = false, length = 80)
    private String bowlingTeam;

    @Column(name = "bowling_team_code", nullable = false, length = 10)
    private String bowlingTeamCode;

    @Column(nullable = false)
    private int runs = 0;

    @Column(nullable = false)
    private int wickets = 0;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls = 0;

    @Column(name = "extras_wide", nullable = false)
    private int extrasWide = 0;

    @Column(name = "extras_no_ball", nullable = false)
    private int extrasNoBall = 0;

    @Column(name = "is_completed", nullable = false)
    private boolean completed = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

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

    public String getOversFormatted() {
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public double getRunRate() {
        if (legalBalls == 0) return 0.0;
        return Math.round((runs * 6.0 / legalBalls) * 100.0) / 100.0;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }
    public int getInningsNumber() { return inningsNumber; }
    public void setInningsNumber(int inningsNumber) { this.inningsNumber = inningsNumber; }
    public String getBattingTeam() { return battingTeam; }
    public void setBattingTeam(String battingTeam) { this.battingTeam = battingTeam; }
    public String getBattingTeamCode() { return battingTeamCode; }
    public void setBattingTeamCode(String battingTeamCode) { this.battingTeamCode = battingTeamCode; }
    public String getBowlingTeam() { return bowlingTeam; }
    public void setBowlingTeam(String bowlingTeam) { this.bowlingTeam = bowlingTeam; }
    public String getBowlingTeamCode() { return bowlingTeamCode; }
    public void setBowlingTeamCode(String bowlingTeamCode) { this.bowlingTeamCode = bowlingTeamCode; }
    public int getRuns() { return runs; }
    public void setRuns(int runs) { this.runs = runs; }
    public int getWickets() { return wickets; }
    public void setWickets(int wickets) { this.wickets = wickets; }
    public int getLegalBalls() { return legalBalls; }
    public void setLegalBalls(int legalBalls) { this.legalBalls = legalBalls; }
    public int getExtrasWide() { return extrasWide; }
    public void setExtrasWide(int extrasWide) { this.extrasWide = extrasWide; }
    public int getExtrasNoBall() { return extrasNoBall; }
    public void setExtrasNoBall(int extrasNoBall) { this.extrasNoBall = extrasNoBall; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
