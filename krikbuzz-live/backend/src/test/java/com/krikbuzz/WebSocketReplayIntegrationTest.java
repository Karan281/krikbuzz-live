package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.entity.Innings;
import com.krikbuzz.entity.MatchEntity;
import com.krikbuzz.repository.InningsRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.simulator.CricketBallSimulator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebSocketReplayIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired private MatchRepository matchRepository;
    @Autowired private InningsRepository inningsRepository;
    @Autowired private CricketBallSimulator simulator;
    @Autowired private ObjectMapper objectMapper;

    @BeforeEach
    void setup() {
        if (!matchRepository.existsById("demo")) {
            MatchEntity m = new MatchEntity();
            m.setId("demo");
            m.setTitle("India vs Australia");
            m.setSeriesName("WS Test");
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
    }

    @Test
    void reconnectReplaysMissedBallsInOrderAndReceivesLiveDeliveryWithinOneSecond() throws Exception {
        // Generate 4 balls before client connects
        for (int i = 0; i < 4; i++) {
            simulator.simulateSingleBall("demo");
        }

        List<Integer> receivedSeqs = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch replayLatch = new CountDownLatch(2); // Expect seq 3 & 4 replayed when since=2
        CountDownLatch liveLatch = new CountDownLatch(1);   // Expect seq 5 live

        StandardWebSocketClient client = new StandardWebSocketClient();
        WebSocketSession session = client.execute(new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession s, TextMessage msg) throws Exception {
                JsonNode node = objectMapper.readTree(msg.getPayload());
                if ("ball".equals(node.path("type").asText())) {
                    int seq = node.path("seq").asInt();
                    receivedSeqs.add(seq);
                    if (seq == 3 || seq == 4) replayLatch.countDown();
                    if (seq == 5) liveLatch.countDown();
                }
            }
        }, URI.create("ws://localhost:" + port + "/ws?matchId=demo&since=2").toString()).get(5, TimeUnit.SECONDS);

        assertTrue(replayLatch.await(3, TimeUnit.SECONDS), "Should replay missed balls 3 and 4");

        long start = System.currentTimeMillis();
        simulator.simulateSingleBall("demo"); // seq 5
        assertTrue(liveLatch.await(1, TimeUnit.SECONDS), "Should deliver live ball within 1 second");
        long elapsed = System.currentTimeMillis() - start;
        assertTrue(elapsed < 1000, "Live broadcast latency must be under 1s, was " + elapsed + "ms");

        assertEquals(List.of(3, 4, 5), receivedSeqs, "Must receive strictly ordered unique balls");
        session.close();
    }
}
