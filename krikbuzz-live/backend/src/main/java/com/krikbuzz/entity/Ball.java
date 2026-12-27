package com.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "balls", uniqueConstraints = {
        @UniqueConstraint(name = "uk_balls_match_seq", columnNames = {"match_id", "seq"})
}, indexes = {
        @Index(name = "idx_balls_match_innings_over", columnList = "match_id, innings_number, over_number"),
        @Index(name = "idx_balls_match_seq", columnList = "match_id, seq"),
        @Index(name = "idx_balls_striker", columnList = "match_id, striker_name"),
        @Index(name = "idx_balls_bowler", columnList = "match_id, bowler_name")
})
public class Ball {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(nullable = false)
    private int seq;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "ball_in_over", nullable = false)
    private int ballInOver;

    @Column(name = "is_legal", nullable = false)
    private boolean legal = true;

    @Column(nullable = false, length = 20)
    private String outcome;

    @Column(name = "runs_batter", nullable = false)
    private int runsBatter;

    @Column(name = "runs_extras", nullable = false)
    private int runsExtras;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Column(name = "extra_type", length = 16)
    private String extraType;

    @Column(name = "is_wicket", nullable = false)
    private boolean wicket;

    @Column(name = "wicket_type", length = 40)
    private String wicketType;

    @Column(name = "striker_name", nullable = false, length = 80)
    private String strikerName;

    @Column(name = "non_striker_name", nullable = false, length = 80)
    private String nonStrikerName;

    @Column(name = "bowler_name", nullable = false, length = 80)
    private String bowlerName;

    @Column(name = "dismissed_player", length = 80)
    private String dismissedPlayer;

    @Column(name = "innings_score", nullable = false)
    private int inningsScore;

    @Column(name = "innings_wickets", nullable = false)
    private int inningsWickets;

    @Column(name = "innings_legal_balls", nullable = false)
    private int inningsLegalBalls;

    @Column(name = "commentary_text", length = 400)
    private String commentaryText;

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

    public String getOverDisplay() {
        return overNumber + "." + ballInOver;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }
    public int getInningsNumber() { return inningsNumber; }
    public void setInningsNumber(int inningsNumber) { this.inningsNumber = inningsNumber; }
    public int getSeq() { return seq; }
    public void setSeq(int seq) { this.seq = seq; }
    public int getOverNumber() { return overNumber; }
    public void setOverNumber(int overNumber) { this.overNumber = overNumber; }
    public int getBallInOver() { return ballInOver; }
    public void setBallInOver(int ballInOver) { this.ballInOver = ballInOver; }
    public boolean isLegal() { return legal; }
    public void setLegal(boolean legal) { this.legal = legal; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public int getRunsBatter() { return runsBatter; }
    public void setRunsBatter(int runsBatter) { this.runsBatter = runsBatter; }
    public int getRunsExtras() { return runsExtras; }
    public void setRunsExtras(int runsExtras) { this.runsExtras = runsExtras; }
    public int getTotalRuns() { return totalRuns; }
    public void setTotalRuns(int totalRuns) { this.totalRuns = totalRuns; }
    public String getExtraType() { return extraType; }
    public void setExtraType(String extraType) { this.extraType = extraType; }
    public boolean isWicket() { return wicket; }
    public void setWicket(boolean wicket) { this.wicket = wicket; }
    public String getWicketType() { return wicketType; }
    public void setWicketType(String wicketType) { this.wicketType = wicketType; }
    public String getStrikerName() { return strikerName; }
    public void setStrikerName(String strikerName) { this.strikerName = strikerName; }
    public String getNonStrikerName() { return nonStrikerName; }
    public void setNonStrikerName(String nonStrikerName) { this.nonStrikerName = nonStrikerName; }
    public String getBowlerName() { return bowlerName; }
    public void setBowlerName(String bowlerName) { this.bowlerName = bowlerName; }
    public String getDismissedPlayer() { return dismissedPlayer; }
    public void setDismissedPlayer(String dismissedPlayer) { this.dismissedPlayer = dismissedPlayer; }
    public int getInningsScore() { return inningsScore; }
    public void setInningsScore(int inningsScore) { this.inningsScore = inningsScore; }
    public int getInningsWickets() { return inningsWickets; }
    public void setInningsWickets(int inningsWickets) { this.inningsWickets = inningsWickets; }
    public int getInningsLegalBalls() { return inningsLegalBalls; }
    public void setInningsLegalBalls(int inningsLegalBalls) { this.inningsLegalBalls = inningsLegalBalls; }
    public String getCommentaryText() { return commentaryText; }
    public void setCommentaryText(String commentaryText) { this.commentaryText = commentaryText; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
