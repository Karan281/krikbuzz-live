package com.krikbuzz.service;

import com.krikbuzz.dto.MatchDtos.BatterStat;
import com.krikbuzz.dto.MatchDtos.BowlerStat;
import com.krikbuzz.dto.MatchDtos.OverSummary;
import com.krikbuzz.entity.Ball;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class ScorecardBuilder {

    private static class BatterAcc {
        final String name;
        int runs = 0;
        int balls = 0;
        int fours = 0;
        int sixes = 0;
        boolean out = false;
        String dismissal = "not out";

        BatterAcc(String name) { this.name = name; }
    }

    private static class BowlerAcc {
        final String name;
        int legalBalls = 0;
        int runsConceded = 0;
        int wickets = 0;

        BowlerAcc(String name) { this.name = name; }
    }

    public List<BatterStat> buildBattingCard(List<Ball> balls) {
        LinkedHashMap<String, BatterAcc> map = new LinkedHashMap<>();
        for (Ball b : balls) {
            BatterAcc striker = map.computeIfAbsent(b.getStrikerName(), BatterAcc::new);
            map.computeIfAbsent(b.getNonStrikerName(), BatterAcc::new);

            // Wides do not count as balls faced by the batter
            if (!"WD".equalsIgnoreCase(b.getExtraType())) {
                striker.balls++;
            }
            striker.runs += b.getRunsBatter();
            if ("4".equals(b.getOutcome())) striker.fours++;
            if ("6".equals(b.getOutcome())) striker.sixes++;

            if (b.isWicket()) {
                String dismissed = (b.getDismissedPlayer() != null && !b.getDismissedPlayer().isBlank())
                        ? b.getDismissedPlayer()
                        : b.getStrikerName();
                BatterAcc outAcc = map.computeIfAbsent(dismissed, BatterAcc::new);
                outAcc.out = true;
                String wType = b.getWicketType() == null ? "out" : b.getWicketType();
                outAcc.dismissal = wType + " b " + b.getBowlerName();
            }
        }

        List<BatterStat> result = new ArrayList<>();
        for (BatterAcc acc : map.values()) {
            double sr = acc.balls == 0 ? 0.0 : Math.round((acc.runs * 100.0 / acc.balls) * 10.0) / 10.0;
            result.add(new BatterStat(acc.name, acc.runs, acc.balls, acc.fours, acc.sixes, sr, acc.out, acc.dismissal));
        }
        return result;
    }

    public List<BowlerStat> buildBowlingCard(List<Ball> balls) {
        LinkedHashMap<String, BowlerAcc> map = new LinkedHashMap<>();
        for (Ball b : balls) {
            BowlerAcc bowler = map.computeIfAbsent(b.getBowlerName(), BowlerAcc::new);
            if (b.isLegal()) {
                bowler.legalBalls++;
            }
            bowler.runsConceded += b.getTotalRuns();
            if (b.isWicket() && !"RUN_OUT".equalsIgnoreCase(b.getWicketType())) {
                bowler.wickets++;
            }
        }

        List<BowlerStat> result = new ArrayList<>();
        for (BowlerAcc acc : map.values()) {
            String overs = (acc.legalBalls / 6) + "." + (acc.legalBalls % 6);
            double econ = acc.legalBalls == 0 ? 0.0 : Math.round((acc.runsConceded * 6.0 / acc.legalBalls) * 100.0) / 100.0;
            result.add(new BowlerStat(acc.name, acc.legalBalls, overs, acc.runsConceded, acc.wickets, econ));
        }
        return result;
    }

    public List<OverSummary> buildOverSummaries(List<Ball> balls) {
        LinkedHashMap<String, List<Ball>> grouped = new LinkedHashMap<>();
        for (Ball b : balls) {
            String key = b.getInningsNumber() + ":" + b.getOverNumber();
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(b);
        }

        List<OverSummary> summaries = new ArrayList<>();
        for (List<Ball> overBalls : grouped.values()) {
            Ball first = overBalls.get(0);
            int runs = overBalls.stream().mapToInt(Ball::getTotalRuns).sum();
            int wickets = (int) overBalls.stream().filter(Ball::isWicket).count();
            List<String> badges = overBalls.stream().map(Ball::getOutcome).toList();
            summaries.add(new OverSummary(first.getInningsNumber(), first.getOverNumber(), runs, wickets, badges));
        }
        return summaries;
    }
}
