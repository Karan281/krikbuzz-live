-- ============================================================
-- Krikbuzz Live - MySQL Database Schema
-- Matches Hibernate JPA entities (snake_case)
-- ============================================================

CREATE DATABASE IF NOT EXISTS krikbuzz_live
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE krikbuzz_live;

-- 1. Users table (FAN / ADMIN roles, BCrypt hashed passwords)
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(160) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'FAN',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email),
    INDEX idx_users_role (role)
) ENGINE=InnoDB;

-- 2. Matches table
CREATE TABLE IF NOT EXISTS matches (
    id VARCHAR(64) PRIMARY KEY,
    title VARCHAR(180) NOT NULL,
    series_name VARCHAR(120) NOT NULL,
    venue VARCHAR(180) NOT NULL,
    format VARCHAR(20) NOT NULL DEFAULT 'T20',
    total_overs INT NOT NULL DEFAULT 20,
    team_a_name VARCHAR(80) NOT NULL,
    team_a_code VARCHAR(10) NOT NULL,
    team_a_color VARCHAR(20) NOT NULL DEFAULT '#1d4ed8',
    team_b_name VARCHAR(80) NOT NULL,
    team_b_code VARCHAR(10) NOT NULL,
    team_b_color VARCHAR(20) NOT NULL DEFAULT '#d97706',
    status VARCHAR(24) NOT NULL DEFAULT 'LIVE',
    toss_summary VARCHAR(200),
    current_innings_num INT NOT NULL DEFAULT 1,
    target_score INT NULL,
    winner_summary VARCHAR(200) NULL,
    simulation_enabled TINYINT(1) NOT NULL DEFAULT 1,
    last_seq INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_matches_status (status)
) ENGINE=InnoDB;

-- 3. Innings table
CREATE TABLE IF NOT EXISTS innings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    innings_number INT NOT NULL,
    batting_team VARCHAR(80) NOT NULL,
    batting_team_code VARCHAR(10) NOT NULL,
    bowling_team VARCHAR(80) NOT NULL,
    bowling_team_code VARCHAR(10) NOT NULL,
    runs INT NOT NULL DEFAULT 0,
    wickets INT NOT NULL DEFAULT 0,
    legal_balls INT NOT NULL DEFAULT 0,
    extras_wide INT NOT NULL DEFAULT 0,
    extras_no_ball INT NOT NULL DEFAULT 0,
    is_completed TINYINT(1) NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_innings_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
    CONSTRAINT uk_innings_match_num UNIQUE (match_id, innings_number),
    INDEX idx_innings_match (match_id)
) ENGINE=InnoDB;

-- 4. Balls table (append-only, strictly increasing sequence number per match)
CREATE TABLE IF NOT EXISTS balls (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    innings_number INT NOT NULL,
    seq INT NOT NULL,
    over_number INT NOT NULL,
    ball_in_over INT NOT NULL,
    is_legal TINYINT(1) NOT NULL DEFAULT 1,
    outcome VARCHAR(20) NOT NULL,
    runs_batter INT NOT NULL DEFAULT 0,
    runs_extras INT NOT NULL DEFAULT 0,
    total_runs INT NOT NULL DEFAULT 0,
    extra_type VARCHAR(16) NULL,
    is_wicket TINYINT(1) NOT NULL DEFAULT 0,
    wicket_type VARCHAR(40) NULL,
    striker_name VARCHAR(80) NOT NULL,
    non_striker_name VARCHAR(80) NOT NULL,
    bowler_name VARCHAR(80) NOT NULL,
    dismissed_player VARCHAR(80) NULL,
    innings_score INT NOT NULL,
    innings_wickets INT NOT NULL,
    innings_legal_balls INT NOT NULL,
    commentary_text VARCHAR(400) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_balls_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
    CONSTRAINT uk_balls_match_seq UNIQUE (match_id, seq),
    INDEX idx_balls_match_innings_over (match_id, innings_number, over_number),
    INDEX idx_balls_match_seq (match_id, seq),
    INDEX idx_balls_striker (match_id, striker_name),
    INDEX idx_balls_bowler (match_id, bowler_name)
) ENGINE=InnoDB;

-- 5. Predictions table (one prediction per user per match/innings/over)
CREATE TABLE IF NOT EXISTS predictions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    innings_number INT NOT NULL,
    over_number INT NOT NULL,
    predicted_bucket VARCHAR(16) NOT NULL,
    actual_runs INT NULL,
    actual_bucket VARCHAR(16) NULL,
    points_awarded INT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_predictions_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
    CONSTRAINT fk_predictions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_predictions_user_over UNIQUE (match_id, user_id, innings_number, over_number),
    INDEX idx_predictions_scoring (match_id, innings_number, over_number, status),
    INDEX idx_predictions_user (user_id)
) ENGINE=InnoDB;

-- 6. Chat messages table
CREATE TABLE IF NOT EXISTS chat_messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    user_name VARCHAR(100) NOT NULL,
    user_role VARCHAR(20) NOT NULL DEFAULT 'FAN',
    message_text VARCHAR(500) NOT NULL,
    moderation_status VARCHAR(20) NOT NULL DEFAULT 'APPROVED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_chat_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
    CONSTRAINT fk_chat_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_chat_match_created (match_id, created_at)
) ENGINE=InnoDB;

-- 7. Leaderboard table
CREATE TABLE IF NOT EXISTS leaderboard (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    total_points INT NOT NULL DEFAULT 0,
    correct_predictions INT NOT NULL DEFAULT 0,
    adjacent_predictions INT NOT NULL DEFAULT 0,
    total_predictions INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_leaderboard_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
    CONSTRAINT fk_leaderboard_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_leaderboard_match_user UNIQUE (match_id, user_id),
    INDEX idx_leaderboard_rank (match_id, total_points DESC, correct_predictions DESC)
) ENGINE=InnoDB;

-- 8. AI Commentary table (asynchronous one-line commentary per ball)
CREATE TABLE IF NOT EXISTS ai_commentary (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL,
    ball_id BIGINT NOT NULL,
    ball_seq INT NOT NULL,
    commentary_line VARCHAR(400) NOT NULL,
    source VARCHAR(24) NOT NULL DEFAULT 'GEMINI',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_ai_comm_match FOREIGN KEY (match_id) REFERENCES matches(id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_comm_ball FOREIGN KEY (ball_id) REFERENCES balls(id) ON DELETE CASCADE,
    CONSTRAINT uk_ai_comm_ball UNIQUE (ball_id),
    INDEX idx_ai_comm_match_seq (match_id, ball_seq)
) ENGINE=InnoDB;
