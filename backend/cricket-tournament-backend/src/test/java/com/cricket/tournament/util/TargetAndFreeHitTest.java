package com.cricket.tournament.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import com.cricket.tournament.entity.BallDelivery;
import com.cricket.tournament.entity.Innings;
import com.cricket.tournament.entity.Match;

class TargetAndFreeHitTest {

    private static Innings innings(Match match, int number, Integer overs, int runs) {
        Innings i = new Innings();
        i.setMatch(match);
        i.setInningsNumber(number);
        i.setOversLimit(overs);
        i.setTotalRuns(runs);
        return i;
    }

    @Test
    void targetIsOneMoreThanTheFirstInningsWhenOversAreUnchanged() {
        Match m = new Match();
        assertEquals(151, TargetCalculator.target(innings(m, 1, 20, 150), innings(m, 2, 20, 0)));
    }

    @Test
    void targetIsScaledByTheOversAvailableAndRoundedDown() {
        Match m = new Match();
        // 150 off 20 overs, chase shortened to 10: par 75, target 76
        assertEquals(75, TargetCalculator.par(innings(m, 1, 20, 150), innings(m, 2, 10, 0)));
        assertEquals(76, TargetCalculator.target(innings(m, 1, 20, 150), innings(m, 2, 10, 0)));
        // 151 off 20, chase of 15 overs: floor(113.25) = 113, target 114
        assertEquals(114, TargetCalculator.target(innings(m, 1, 20, 151), innings(m, 2, 15, 0)));
    }

    @Test
    void anUmpireSuppliedTargetAlwaysWins() {
        Match m = new Match();
        m.setRevisedTarget(99);
        assertEquals(99, TargetCalculator.target(innings(m, 1, 20, 150), innings(m, 2, 10, 0)));
    }

    @Test
    void aManualTargetDoesNotApplyToTheSuperOver() {
        Match m = new Match();
        m.setRevisedTarget(99);
        Innings superOver = innings(m, 4, 1, 0);
        superOver.setSuperOver(true);
        assertEquals(11, TargetCalculator.target(innings(m, 3, 1, 10), superOver));
    }

    private static BallDelivery ball(int wide, int noBall, boolean dead) {
        BallDelivery d = new BallDelivery();
        d.setWideRuns(wide);
        d.setNoBallRuns(noBall);
        d.setDead(dead);
        return d;
    }

    @Test
    void aNoBallGivesAFreeHitThatSurvivesWidesAndRetirements() {
        assertFalse(FreeHit.isActive(List.of()));
        assertFalse(FreeHit.isActive(List.of(ball(0, 0, false))));
        assertTrue(FreeHit.isActive(List.of(ball(0, 1, false))));
        assertTrue(FreeHit.isActive(List.of(ball(0, 1, false), ball(1, 0, false))));
        assertTrue(FreeHit.isActive(List.of(ball(0, 1, false), ball(0, 0, true))));
        assertTrue(FreeHit.isActive(List.of(ball(0, 1, false), ball(0, 1, false))));
        assertFalse(FreeHit.isActive(List.of(ball(0, 1, false), ball(0, 0, false))));
    }

    @Test
    void paginationSlicesAndReportsTheTotal() {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            all.add(i);
        }
        ResponseEntity<List<Integer>> everything = PageUtil.respond(all, null, null);
        assertEquals(25, everything.getBody().size());

        ResponseEntity<List<Integer>> page = PageUtil.respond(all, 1, 10);
        assertEquals(List.of(10, 11, 12, 13, 14, 15, 16, 17, 18, 19), page.getBody());
        assertEquals("25", page.getHeaders().getFirst("X-Total-Count"));

        assertEquals(5, PageUtil.respond(all, 2, 10).getBody().size());
        assertTrue(PageUtil.respond(all, 9, 10).getBody().isEmpty());
        assertEquals(PageUtil.MAX_SIZE >= 200, true);
        assertEquals(25, PageUtil.respond(all, 0, 1000).getBody().size());
        assertEquals(1, PageUtil.respond(all, -3, 0).getBody().size());
    }
}
