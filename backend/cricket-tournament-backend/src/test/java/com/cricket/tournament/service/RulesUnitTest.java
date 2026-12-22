package com.cricket.tournament.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.cricket.tournament.entity.Team;

class RulesUnitTest {

    private static Team team(String name) {
        Team t = new Team();
        t.setName(name);
        return t;
    }

    @Test
    void netRunRateIsScoredRunRateMinusConcededRunRate() {
        Team t = new Team();
        t.setRunsScored(180);
        t.setBallsFaced(120);       // 9.0 an over
        t.setRunsConceded(150);
        t.setBallsBowled(120);      // 7.5 an over
        assertEquals(1.5, TeamService.netRunRate(t), 0.0001);
    }

    @Test
    void netRunRateIsZeroBeforeAnyBallsAreBowled() {
        assertEquals(0.0, TeamService.netRunRate(new Team()), 0.0);
    }

    @Test
    void followOnLeadDependsOnTheLengthOfTheMatch() {
        assertEquals(200, MatchResultService.followOnLead(null));
        assertEquals(200, MatchResultService.followOnLead(5));
        assertEquals(150, MatchResultService.followOnLead(4));
        assertEquals(150, MatchResultService.followOnLead(3));
        assertEquals(100, MatchResultService.followOnLead(2));
        assertEquals(75, MatchResultService.followOnLead(1));
    }

    @Test
    void roundRobinPairsEveryTeamWithEveryOtherTeamExactlyOnce() {
        for (int n = 2; n <= 8; n++) {
            List<Team> teams = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                teams.add(team("T" + i));
            }
            List<Team[]> pairs = FixtureService.pairings(teams, false);
            assertEquals(n * (n - 1) / 2, pairs.size(), "teams=" + n);

            Set<String> seen = new HashSet<>();
            for (Team[] p : pairs) {
                String a = p[0].getName();
                String b = p[1].getName();
                assertTrue(!a.equals(b));
                assertTrue(seen.add(a.compareTo(b) < 0 ? a + b : b + a), "duplicate pair");
            }
        }
    }

    @Test
    void doubleRoundRobinPlaysEveryPairTwiceWithHomeAndAwaySwapped() {
        List<Team> teams = List.of(team("A"), team("B"), team("C"));
        List<Team[]> pairs = FixtureService.pairings(teams, true);
        assertEquals(6, pairs.size());
        for (int i = 0; i < 3; i++) {
            assertEquals(pairs.get(i)[0], pairs.get(i + 3)[1]);
            assertEquals(pairs.get(i)[1], pairs.get(i + 3)[0]);
        }
    }
}
