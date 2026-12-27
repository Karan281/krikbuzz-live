# Krikbuzz Live — Real-Time Cricket Match Centre with AI

A full-stack, real-time cricket match centre featuring an always-live automatic ball simulator, ordered WebSocket ball replay, over run predictions with live leaderboards, moderated fan chat with rate limiting, and grounded **Ask the Match** Q&A powered by MySQL statistics and Google Gemini.

## Project Structure

```text
krikbuzz-live/
├── backend/                  # Java 21 + Spring Boot 3.3 + Maven
│   └── src/main/java/com/krikbuzz/
│       ├── ai/               # GeminiClient, AiCommentaryService, AiModerationService, AskMatchService
│       ├── config/           # AsyncConfig, DataSeeder
│       ├── controller/       # REST endpoints (/api/health, /api/auth/*, /api/matches/*, /api/admin/*)
│       ├── dto/              # Request/response Java records
│       ├── entity/           # 8 JPA entities mapped to MySQL
│       ├── exception/        # ApiException, GlobalExceptionHandler
│       ├── repository/       # Spring Data JPA repositories
│       ├── security/         # JwtService, JwtAuthenticationFilter, SecurityConfig
│       ├── service/          # AuthService, MatchService, PredictionService, ChatService, ScorecardBuilder
│       ├── simulator/        # CricketBallSimulator (1 ball every 3s)
│       └── websocket/        # WebSocketConfig, MatchWebSocketHandler (/ws?matchId=demo&since=0)
├── frontend/                 # React 18 + Vite + Bootstrap 5 + Recharts
│   └── src/
│       ├── assets/           # Stadium hero photography
│       ├── components/       # Navbar, Footer, MatchBadges, MatchSubNav
│       ├── context/          # AuthContext (JWT session)
│       ├── pages/            # Home, Login, Signup, LiveMatch, Predictions, Leaderboard, FanChat, AskMatch, Admin
│       ├── services/         # Axios api.js & reconnecting socket.js
│       └── styles/           # Dark sports theme.css
├── database/
│   └── schema.sql            # Complete MySQL schema (8 tables, indexes, unique & FK constraints)
└── .env.example              # Environment variable template
```

## Technology Stack

- **Frontend:** React 18, Vite, JavaScript, HTML5, CSS3, Bootstrap 5, React Router DOM, Axios, React Context API, native WebSocket client, Recharts
- **Backend:** Java 21, Spring Boot 3.3.6, Spring Web, Spring Data JPA, Spring Security, JWT (JJWT), Spring WebSocket, Hibernate, Maven
- **Database:** MySQL 8
- **AI Integration:** Google Gemini API (backend only — never exposed to React; falls back to verified deterministic database logic when `GEMINI_API_KEY` is omitted)

## Database Setup (MySQL)

```sql
CREATE DATABASE krikbuzz_live CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'krikbuzz'@'localhost' IDENTIFIED BY 'krikbuzz_dev_pass';
GRANT ALL PRIVILEGES ON krikbuzz_live.* TO 'krikbuzz'@'localhost';
FLUSH PRIVILEGES;
```

Load schema:
```bash
mysql -u krikbuzz -pkrikbuzz_dev_pass krikbuzz_live < database/schema.sql
```

## Running the Backend

```bash
cd backend
# Optional: enable live Gemini API phrasing & moderation
export GEMINI_API_KEY=your_key_here
export DB_URL=jdbc:mysql://127.0.0.1:3306/krikbuzz_live?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
export DB_USERNAME=krikbuzz
export DB_PASSWORD=krikbuzz_dev_pass

mvn spring-boot:run
```

Backend starts on `http://localhost:8080`.

### Default Seeded Accounts
- **Admin:** `admin@krikbuzz.live` / `admin123`
- **Fan:** `rahul@krikbuzz.live` / `password123`
- **Fan:** `ananya@krikbuzz.live` / `password123`

## Running the Frontend

```bash
cd frontend
npm install
npm run dev
```

Frontend runs on `http://localhost:5173` and proxies `/api` and `/ws` directly to Spring Boot on port `8080`.

## Running Tests

```bash
cd backend
mvn test
```

Tests verify:
- `PredictionScoringUnitTest` — bucket mapping (`0-5`, `6-10`, `11+`), exact (`10`), adjacent (`3`), and incorrect (`0`) scoring rules.
- `KrikbuzzApiIntegrationTest` — `/api/health`, signup (`FAN`), login (BCrypt/JWT), role enforcement (`403` for FAN on `/simulate`), duplicate & locked-over prediction prevention (`409`), moderation rejection (`422`), rate limit (`429` after 5 msgs/10s), and grounded Ask the Match responses.
- `WebSocketReplayIntegrationTest` — `/ws?matchId=demo&since=2` ordered replay of missed balls without duplicates + sub-1s live delivery.

## Core REST API Contracts

| Method | Endpoint | Auth | Notes |
| --- | --- | --- | --- |
| `GET` | `/api/health` | Public | `{"status":"ok"}` |
| `POST` | `/api/auth/signup` | Public | Assigns `FAN` role, returns `{"token","user"}` |
| `POST` | `/api/auth/login` | Public | Verifies BCrypt password, returns `{"token","user"}` |
| `GET` | `/api/matches` | Public | Lists matches with innings summaries |
| `GET` | `/api/matches/{id}` | Public | Full match detail, scorecard, overs, recent balls |
| `GET` | `/api/matches/{id}/balls?since={seq}` | Public | Returns `{"balls":[]}` in ascending `seq` order |
| `POST` | `/api/matches/{id}/predictions` | Bearer JWT | `{innings, over, bucket}` — locked once over starts |
| `GET` | `/api/matches/{id}/leaderboard` | Public | Ranked fan leaderboard |
| `POST` | `/api/matches/{id}/chat` | Bearer JWT | `{text}` — HTTP 422 on moderation reject, 429 on >5/10s |
| `POST` | `/api/matches/{id}/ask` | Bearer JWT | `{question}` → `{"answer":"..."}` grounded in MySQL |
| `POST` | `/api/matches/{id}/simulate` | ADMIN JWT | Bowl next ball, pause/resume, or reset match |

## WebSocket Contract

Connect to: `ws://localhost:8080/ws?matchId=demo&since=0`

1. Replays all balls with `seq > since` in strictly ascending sequence order (`type: "ball"`).
2. Streams live deliveries as soon as they persist in MySQL (async AI commentary runs in a separate thread pool so slow AI calls never delay live score updates).
3. Also pushes live `commentary`, `chat`, `leaderboard`, and `match_status` events.
