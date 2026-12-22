package com.cricket.tournament.util;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Canonical player roles and tolerant parsing of user input. */
public final class PlayerRoles {

    public static final String BATTER = "BATTER";
    public static final String BOWLER = "BOWLER";
    public static final String ALL_ROUNDER = "ALL_ROUNDER";
    public static final String WICKET_KEEPER = "WICKET_KEEPER";

    public static final Set<String> ALLOWED =
            Set.of(BATTER, BOWLER, ALL_ROUNDER, WICKET_KEEPER);

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("BATSMAN", BATTER),
            Map.entry("BAT", BATTER),
            Map.entry("ALLROUNDER", ALL_ROUNDER),
            Map.entry("WICKETKEEPER", WICKET_KEEPER),
            Map.entry("KEEPER", WICKET_KEEPER),
            Map.entry("WK", WICKET_KEEPER),
            Map.entry("WICKET_KEEPER_BATTER", WICKET_KEEPER),
            Map.entry("WICKET_KEEPER_BATSMAN", WICKET_KEEPER));

    private PlayerRoles() {
    }

    /** "All Rounder", "all-rounder", "allrounder" -> ALL_ROUNDER. Unknown values are returned cleaned. */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String cleaned = toToken(raw);
        return ALIASES.getOrDefault(cleaned, cleaned);
    }

    public static boolean isValid(String raw) {
        return raw != null && ALLOWED.contains(normalize(raw));
    }

    public static boolean canBowl(String raw) {
        String role = normalize(raw);
        return BOWLER.equals(role) || ALL_ROUNDER.equals(role);
    }

    /** Upper-case and turn spaces/hyphens into single underscores (for styles). */
    public static String toToken(String raw) {
        return raw.trim()
                .toUpperCase(Locale.ROOT)
                .replaceAll("[\\s\\-]+", "_");
    }
}
