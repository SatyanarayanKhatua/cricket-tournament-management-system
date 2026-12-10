package com.cricket.tournament.util;

import java.util.List;

import com.cricket.tournament.entity.BallDelivery;

/**
 * A no-ball is followed by a free hit in limited-overs cricket. The free hit
 * stays until a ball is bowled that is neither a wide nor another no-ball.
 */
public final class FreeHit {

    private FreeHit() {
    }

    /** deliveries must be in delivery order (oldest first). */
    public static boolean isActive(List<BallDelivery> deliveries) {
        for (int i = deliveries.size() - 1; i >= 0; i--) {
            BallDelivery d = deliveries.get(i);
            if (d.isDead() || d.getWideRuns() > 0) {
                continue;
            }
            return d.getNoBallRuns() > 0;
        }
        return false;
    }
}
