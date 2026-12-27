package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.entity.Innings;
import com.krikbuzz.entity.MatchEntity;
import com.krikbuzz.entity.User;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.InningsRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.repository.UserRepository;
import com.krikbuzz.simulator.CricketBallSimulator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class KrikbuzzApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private MatchRepository matchRepository;
    @Autowired private InningsRepository inningsRepository;
    @Autowired private BallRepository ballRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private CricketBallSimulator simulator;

    private String adminToken;

    @BeforeEach
    void setup() throws Exception {
        if (!matchRepository.existsById("demo")) {
            MatchEntity m = new MatchEntity();
            m.setId("demo");
            m.setTitle("India vs Australia");
            m.setSeriesName("Test T20");
            m.setVenue("Wankhede");
            m.setFormat("T20");
            m.setTotalOvers(20);
            m.setTeamAName("India");
            m.setTeamACode("IND");
            m.setTeamBName("Australia");
            m.setTeamBCode("AUS");
            m.setStatus(MatchEntity.MatchStatus.LIVE);
            m.setCurrentInningsNum(1);
            m.setSimulationEnabled(true);
            matchRepository.save(m);

            Innings i1 = new Innings();
            i1.setMatchId("demo");
            i1.setInningsNumber(1);
            i1.setBattingTeam("India");
            i1.setBattingTeamCode("IND");
            i1.setBowlingTeam("Australia");
            i1.setBowlingTeamCode("AUS");
            inningsRepository.save(i1);
        } else {
            simulator.resetDemoMatch("demo");
        }

        if (userRepository.findByEmailIgnoreCase("admin-test@krikbuzz.live").isEmpty()) {
            User admin = new User();
            admin.setName("Admin Tester");
            admin.setEmail("admin-test@krikbuzz.live");
            admin.setPasswordHash(passwordEncoder.encode("admin123"));
            admin.setRole(User.Role.ADMIN);
            userRepository.save(admin);
        }

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin-test@krikbuzz.live\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        adminToken = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void healthEndpointReturnsOk() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void authRolesAndAdminSimulationAuthorization() throws Exception {
        String email = "fan-" + System.nanoTime() + "@example.com";
        MvcResult signupRes = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\",\"name\":\"Rahul\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("FAN"))
                .andReturn();

        String fanToken = objectMapper.readTree(signupRes.getResponse().getContentAsString()).get("token").asText();

        // Duplicate email rejected
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\",\"name\":\"Rahul\"}"))
                .andExpect(status().isConflict());

        // FAN cannot simulate
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + fanToken))
                .andExpect(status().isForbidden());

        // ADMIN can simulate
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ball.type").value("ball"))
                .andExpect(jsonPath("$.ball.seq").value(1));

        // Balls endpoint returns sequence in order
        mockMvc.perform(get("/api/matches/demo/balls?since=0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls", hasSize(1)))
                .andExpect(jsonPath("$.balls[0].seq").value(1));
    }

    @Test
    void predictionDuplicateLockAndScoringWorkflow() throws Exception {
        String email = "pred-" + System.nanoTime() + "@example.com";
        MvcResult signupRes = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\",\"name\":\"Ananya\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String token = objectMapper.readTree(signupRes.getResponse().getContentAsString()).get("token").asText();

        // Predict over 0 (1st over) before it starts
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":0,\"bucket\":\"6-10\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));

        // Duplicate prediction rejected
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":0,\"bucket\":\"0-5\"}"))
                .andExpect(status().isConflict());

        // Bowl deliveries until over 0 ends (6 legal balls)
        while (ballRepository.countByMatchIdAndInningsNumberAndLegalTrue("demo", 1) < 6) {
            simulator.simulateSingleBall("demo");
        }

        // Prediction on started/finished over is locked (409)
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":0,\"bucket\":\"11+\"}"))
                .andExpect(status().isConflict());

        // Leaderboard should contain Ananya with scored prediction
        MvcResult lb = mockMvc.perform(get("/api/matches/demo/leaderboard"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode arr = objectMapper.readTree(lb.getResponse().getContentAsString());
        assertTrue(arr.isArray() && arr.size() >= 1);
    }

    @Test
    void chatModerationRateLimitingAndAskMatchWork() throws Exception {
        String email = "chat-" + System.nanoTime() + "@example.com";
        MvcResult signupRes = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\",\"name\":\"Vikram\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String token = objectMapper.readTree(signupRes.getResponse().getContentAsString()).get("token").asText();

        // Abusive message -> 422
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"You are such an idiot!\"}"))
                .andExpect(status().isUnprocessableEntity());

        // 5 valid messages succeed, 6th within 10s returns 429
        for (int i = 1; i <= 5; i++) {
            mockMvc.perform(post("/api/matches/demo/chat")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"Great cricket shot #" + i + "!\"}"))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"One more message too fast!\"}"))
                .andExpect(status().isTooManyRequests());

        // Simulate 3 balls and test Ask the Match grounded answers
        simulator.simulateSingleBall("demo");
        simulator.simulateSingleBall("demo");
        simulator.simulateSingleBall("demo");

        mockMvc.perform(post("/api/matches/demo/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Who is the top scorer?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer", containsString("runs")))
                .andExpect(jsonPath("$.grounded").value(true));

        mockMvc.perform(post("/api/matches/demo/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the weather tomorrow?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer", containsString("verified match data")));
    }
}
