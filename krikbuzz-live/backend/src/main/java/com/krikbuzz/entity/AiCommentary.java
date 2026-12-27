package com.krikbuzz.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ai_commentary", uniqueConstraints = {
        @UniqueConstraint(name = "uk_ai_comm_ball", columnNames = {"ball_id"})
}, indexes = {
        @Index(name = "idx_ai_comm_match_seq", columnList = "match_id, ball_seq")
})
public class AiCommentary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "ball_id", nullable = false)
    private Long ballId;

    @Column(name = "ball_seq", nullable = false)
    private int ballSeq;

    @Column(name = "commentary_line", nullable = false, length = 400)
    private String commentaryLine;

    @Column(nullable = false, length = 24)
    private String source = "GEMINI";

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

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }
    public Long getBallId() { return ballId; }
    public void setBallId(Long ballId) { this.ballId = ballId; }
    public int getBallSeq() { return ballSeq; }
    public void setBallSeq(int ballSeq) { this.ballSeq = ballSeq; }
    public String getCommentaryLine() { return commentaryLine; }
    public void setCommentaryLine(String commentaryLine) { this.commentaryLine = commentaryLine; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
