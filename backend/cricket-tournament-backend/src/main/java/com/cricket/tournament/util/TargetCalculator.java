package com.cricket.tournament.util;

import com.cricket.tournament.entity.Innings;

/**
 * Target for the side batting second in a limited-overs match.
 *
 * If the second innings has fewer overs than the first (e.g. rain cut the
 * match), the target is scaled by the proportion of overs available (the
 * "average run rate" method): par = first-innings runs x overs2 / overs1,
 * rounded down, and the target is par + 1. This is NOT Duckworth-Lewis-Stern,
 * which needs the DLS resource tables and wicket-by-wicket interruption data.
 */
public final class TargetCalculator {

    private TargetCalculator() {
    }

    /** Runs the second innings needs to win. */
    public static int target(Innings first, Innings second) {
        return par(first, second) + 1;
    }

    /** Score at which the second innings ties. */
    public static int par(Innings first, Innings second) {
        // A target supplied by the umpires (official DLS) always wins.
        Integer manual = second.getMatch().getRevisedTarget();
        if (manual != null && second.getInningsNumber() == 2 && !second.isSuperOver()) {
            return manual - 1;
        }

        Integer overs1 = first.getOversLimit();
        Integer overs2 = second.getOversLimit();

        if (overs1 != null && overs2 != null && overs2 < overs1) {
            return (int) ((long) first.getTotalRuns() * overs2 / overs1);
        }
        return first.getTotalRuns();
    }
}
