package com.krikbuzz.config;

import com.krikbuzz.entity.*;
import com.krikbuzz.repository.*;
import com.krikbuzz.simulator.CricketBallSimulator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!test")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final LeaderboardRepository leaderboardRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final CricketBallSimulator simulator;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            UserRepository userRepository,
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            LeaderboardRepository leaderboardRepository,
            ChatMessageRepository chatMessageRepository,
            CricketBallSimulator simulator,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.leaderboardRepository = leaderboardRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.simulator = simulator;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        User admin = ensureUser("Krikbuzz Admin", "admin@krikbuzz.live", "admin123", User.Role.ADMIN);
        User rahul = ensureUser("Rahul Sharma", "rahul@krikbuzz.live", "password123", User.Role.FAN);
        User ananya = ensureUser("Ananya Verma", "ananya@krikbuzz.live", "password123", User.Role.FAN);
        User vikram = ensureUser("Vikram Nair", "vikram@krikbuzz.live", "password123", User.Role.FAN);

        // Seed always-live demo match
        if (!matchRepository.existsById("demo")) {
            MatchEntity demo = new MatchEntity();
            demo.setId("demo");
            demo.setTitle("India vs Australia");
            demo.setSeriesName("Bilateral T20I Series · 3rd T20I");
            demo.setVenue("Wankhede Stadium, Mumbai");
            demo.setFormat("T20");
            demo.setTotalOvers(20);
            demo.setTeamAName("India");
            demo.setTeamACode("IND");
            demo.setTeamAColor("#0ea5e9");
            demo.setTeamBName("Australia");
            demo.setTeamBCode("AUS");
            demo.setTeamBColor("#eab308");
            demo.setStatus(MatchEntity.MatchStatus.LIVE);
            demo.setTossSummary("India won the toss and elected to bat first");
            demo.setCurrentInningsNum(1);
            demo.setSimulationEnabled(true);
            demo.setLastSeq(0);
            matchRepository.save(demo);

            Innings inn1 = new Innings();
            inn1.setMatchId("demo");
            inn1.setInningsNumber(1);
            inn1.setBattingTeam("India");
            inn1.setBattingTeamCode("IND");
            inn1.setBowlingTeam("Australia");
            inn1.setBowlingTeamCode("AUS");
            inningsRepository.save(inn1);

            // Seed 12 initial balls (2 overs) so scorecard, charts & commentary look vibrant immediately
            for (int i = 0; i < 12; i++) {
                simulator.simulateSingleBall("demo");
            }
            log.info("Seeded always-live 'demo' match with initial deliveries.");
        }

        // Seed a couple of showcase matches so the Home Page match grid looks realistic
        if (!matchRepository.existsById("eng-sa-t20")) {
            MatchEntity m2 = new MatchEntity();
            m2.setId("eng-sa-t20");
            m2.setTitle("England vs South Africa");
            m2.setSeriesName("Champions T20 Cup · Group A");
            m2.setVenue("The Oval, London");
            m2.setFormat("T20");
            m2.setTotalOvers(20);
            m2.setTeamAName("England");
            m2.setTeamACode("ENG");
            m2.setTeamAColor("#ef4444");
            m2.setTeamBName("South Africa");
            m2.setTeamBCode("RSA");
            m2.setTeamBColor("#10b981");
            m2.setStatus(MatchEntity.MatchStatus.UPCOMING);
            m2.setTossSummary("Starts today · 7:30 PM IST");
            m2.setCurrentInningsNum(1);
            m2.setSimulationEnabled(false);
            matchRepository.save(m2);
        }

        if (!matchRepository.existsById("nz-pak-odi")) {
            MatchEntity m3 = new MatchEntity();
            m3.setId("nz-pak-odi");
            m3.setTitle("New Zealand vs Pakistan");
            m3.setSeriesName("Tri-Nation ODI Series · Final");
            m3.setVenue("Eden Park, Auckland");
            m3.setFormat("ODI");
            m3.setTotalOvers(50);
            m3.setTeamAName("New Zealand");
            m3.setTeamACode("NZ");
            m3.setTeamAColor("#94a3b8");
            m3.setTeamBName("Pakistan");
            m3.setTeamBCode("PAK");
            m3.setTeamBColor("#22c55e");
            m3.setStatus(MatchEntity.MatchStatus.COMPLETED);
            m3.setTossSummary("New Zealand won the toss and opted to bat");
            m3.setCurrentInningsNum(2);
            m3.setTargetScore(284);
            m3.setWinnerSummary("New Zealand won by 17 runs");
            m3.setSimulationEnabled(false);
            matchRepository.save(m3);

            Innings i1 = new Innings();
            i1.setMatchId("nz-pak-odi");
            i1.setInningsNumber(1);
            i1.setBattingTeam("New Zealand");
            i1.setBattingTeamCode("NZ");
            i1.setBowlingTeam("Pakistan");
            i1.setBowlingTeamCode("PAK");
            i1.setRuns(283);
            i1.setWickets(7);
            i1.setLegalBalls(300);
            i1.setCompleted(true);
            inningsRepository.save(i1);

            Innings i2 = new Innings();
            i2.setMatchId("nz-pak-odi");
            i2.setInningsNumber(2);
            i2.setBattingTeam("Pakistan");
            i2.setBattingTeamCode("PAK");
            i2.setBowlingTeam("New Zealand");
            i2.setBowlingTeamCode("NZ");
            i2.setRuns(266);
            i2.setWickets(9);
            i2.setLegalBalls(300);
            i2.setCompleted(true);
            inningsRepository.save(i2);
        }

        // Seed starter leaderboard rows for demo match
        seedLeaderboardIfMissing("demo", ananya.getId(), 26, 2, 2, 5);
        seedLeaderboardIfMissing("demo", rahul.getId(), 23, 2, 1, 5);
        seedLeaderboardIfMissing("demo", vikram.getId(), 16, 1, 2, 5);

        // Seed starter fan chat messages if empty
        if (chatMessageRepository.count() == 0) {
            seedChat("demo", rahul, "Wankhede lights are on and this track looks quick tonight!");
            seedChat("demo", ananya, "Predicting 6-10 runs in the next over, bowlers hitting hard lengths.");
            seedChat("demo", vikram, "What a crisp start! Keep the strike rotating.");
            seedChat("demo", admin, "Welcome to Krikbuzz Live! Over predictions lock the moment an over begins.");
        }
    }

    private User ensureUser(String name, String email, String rawPassword, User.Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User u = new User();
            u.setName(name);
            u.setEmail(email);
            u.setPasswordHash(passwordEncoder.encode(rawPassword));
            u.setRole(role);
            return userRepository.save(u);
        });
    }

    private void seedLeaderboardIfMissing(String matchId, Long userId, int pts, int correct, int adj, int total) {
        if (leaderboardRepository.findByMatchIdAndUserId(matchId, userId).isEmpty()) {
            LeaderboardEntry e = new LeaderboardEntry();
            e.setMatchId(matchId);
            e.setUserId(userId);
            e.setTotalPoints(pts);
            e.setCorrectPredictions(correct);
            e.setAdjacentPredictions(adj);
            e.setTotalPredictions(total);
            leaderboardRepository.save(e);
        }
    }

    private void seedChat(String matchId, User user, String text) {
        ChatMessage m = new ChatMessage();
        m.setMatchId(matchId);
        m.setUserId(user.getId());
        m.setUserName(user.getName());
        m.setUserRole(user.getRole().name());
        m.setMessageText(text);
        m.setModerationStatus("APPROVED");
        chatMessageRepository.save(m);
    }
}
