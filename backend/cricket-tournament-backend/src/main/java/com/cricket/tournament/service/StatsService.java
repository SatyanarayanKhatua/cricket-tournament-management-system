package com.cricket.tournament.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.cricket.tournament.dto.FallOfWicketResponse;
import com.cricket.tournament.dto.PartnershipResponse;
import com.cricket.tournament.dto.PlayerStatsResponse;
import com.cricket.tournament.entity.BallDelivery;
import com.cricket.tournament.entity.Innings;
import com.cricket.tournament.entity.Player;
import com.cricket.tournament.repository.BallDeliveryRepository;
import com.cricket.tournament.repository.InningsRepository;
import com.cricket.tournament.repository.PlayerRepository;
import com.cricket.tournament.repository.TournamentRepository;

/** Career / tournament statistics, fall of wickets and partnerships. */
@Service
public class StatsService {

    private final BallDeliveryRepository deliveryRepository;
    private final InningsRepository inningsRepository;
    private final PlayerRepository playerRepository;
    private final TournamentRepository tournamentRepository;

    public StatsService(BallDeliveryRepository deliveryRepository,
            InningsRepository inningsRepository, PlayerRepository playerRepository,
            TournamentRepository tournamentRepository) {
        this.deliveryRepository = deliveryRepository;
        this.inningsRepository = inningsRepository;
        this.playerRepository = playerRepository;
        this.tournamentRepository = tournamentRepository;
    }

    // ---------- player and tournament statistics ----------

    @Transactional(readOnly = true)
    public PlayerStatsResponse getPlayerStats(Long playerId) {

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Player not found with ID: " + playerId));

        Agg agg = aggregate(deliveryRepository.findInvolving(playerId)).get(playerId);
        return toResponse(player, agg == null ? new Agg() : agg);
    }

    @Transactional(readOnly = true)
    public List<PlayerStatsResponse> topBatters(Long tournamentId, int limit) {

        List<PlayerStatsResponse> all = tournamentStats(tournamentId);
        return all.stream()
                .filter(s -> s.getBatting().innings > 0)
                .sorted(Comparator
                        .comparingInt((PlayerStatsResponse s) -> s.getBatting().runs).reversed()
                        .thenComparing(Comparator.comparingDouble(
                                (PlayerStatsResponse s) -> s.getBatting().strikeRate).reversed()))
                .limit(clamp(limit)).toList();
    }

    @Transactional(readOnly = true)
    public List<PlayerStatsResponse> topBowlers(Long tournamentId, int limit) {

        List<PlayerStatsResponse> all = tournamentStats(tournamentId);
        return all.stream()
                .filter(s -> s.getBowling().legalBalls > 0)
                .sorted(Comparator
                        .comparingInt((PlayerStatsResponse s) -> s.getBowling().wickets).reversed()
                        .thenComparingDouble(s -> s.getBowling().economy))
                .limit(clamp(limit)).toList();
    }

    private int clamp(int limit) {
        return Math.min(Math.max(limit, 1), 50);
    }

    private List<PlayerStatsResponse> tournamentStats(Long tournamentId) {

        if (!tournamentRepository.existsById(tournamentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Tournament not found with ID: " + tournamentId);
        }

        Map<Long, Agg> byPlayer = aggregate(deliveryRepository.findByTournament(tournamentId));
        List<PlayerStatsResponse> result = new ArrayList<>();

        for (Map.Entry<Long, Agg> e : byPlayer.entrySet()) {
            playerRepository.findById(e.getKey())
                    .ifPresent(p -> result.add(toResponse(p, e.getValue())));
        }
        return result;
    }

    /** Running totals for one player. */
    private static final class Agg {
        final Set<Long> matches = new HashSet<>();
        final Set<Long> battingInnings = new HashSet<>();
        final Map<Long, Integer> runsByInnings = new HashMap<>();
        int runs, balls, fours, sixes, outs;
        final Set<Long> bowlingInnings = new HashSet<>();
        final Map<Long, int[]> bowlByInnings = new HashMap<>();   // [wickets, runs]
        int legalBalls, runsConceded, wickets;
        int catches, stumpings, runOuts;
    }

    private Map<Long, Agg> aggregate(List<BallDelivery> deliveries) {

        Map<Long, Agg> map = new LinkedHashMap<>();

        for (BallDelivery d : deliveries) {
            Long inningsId = d.getInnings().getId();
            Long matchId = d.getInnings().getMatch().getId();

            // Appearances at the crease (the retirement rows count too).
            for (Player p : new Player[] {d.getStriker(), d.getNonStriker()}) {
                Agg a = map.computeIfAbsent(p.getId(), k -> new Agg());
                a.matches.add(matchId);
                a.battingInnings.add(inningsId);
            }

            if (!d.isDead()) {
                Agg s = map.get(d.getStriker().getId());
                s.runs += d.getBatRuns();
                s.runsByInnings.merge(inningsId, d.getBatRuns(), Integer::sum);
                if (d.getWideRuns() == 0) {
                    s.balls++;
                }
                if (d.getBatRuns() == 4) {
                    s.fours++;
                }
                if (d.getBatRuns() == 6) {
                    s.sixes++;
                }

                Agg b = map.computeIfAbsent(d.getBowler().getId(), k -> new Agg());
                b.matches.add(matchId);
                b.bowlingInnings.add(inningsId);
                if (d.isLegalDelivery()) {
                    b.legalBalls++;
                }
                b.runsConceded += d.getBowlerRunsConceded();
                int w = d.isBowlerWicket() ? 1 : 0;
                b.wickets += w;
                int[] inn = b.bowlByInnings.computeIfAbsent(inningsId, k -> new int[2]);
                inn[0] += w;
                inn[1] += d.getBowlerRunsConceded();
            }

            if (d.isWicket() && d.getDismissedPlayer() != null
                    && !"RETIRED_HURT".equalsIgnoreCase(d.getDismissalType())) {
                Agg out = map.computeIfAbsent(d.getDismissedPlayer().getId(), k -> new Agg());
                out.matches.add(matchId);
                out.battingInnings.add(inningsId);
                out.outs++;
            }

            if (d.getFielder() != null && d.isWicket()) {
                Agg f = map.computeIfAbsent(d.getFielder().getId(), k -> new Agg());
                f.matches.add(matchId);
                String type = d.getDismissalType();
                if ("CAUGHT".equalsIgnoreCase(type)) {
                    f.catches++;
                } else if ("STUMPED".equalsIgnoreCase(type)) {
                    f.stumpings++;
                } else if ("RUN_OUT".equalsIgnoreCase(type)) {
                    f.runOuts++;
                }
            }
        }
        return map;
    }

    private PlayerStatsResponse toResponse(Player player, Agg a) {

        PlayerStatsResponse r = new PlayerStatsResponse();
        r.setPlayerId(player.getId());
        r.setName(player.getName());
        r.setTeamName(player.getTeam().getName());
        r.setMatches(a.matches.size());

        PlayerStatsResponse.Batting bat = r.getBatting();
        bat.innings = a.battingInnings.size();
        bat.runs = a.runs;
        bat.ballsFaced = a.balls;
        bat.fours = a.fours;
        bat.sixes = a.sixes;
        bat.notOuts = Math.max(0, bat.innings - a.outs);
        for (int score : a.runsByInnings.values()) {
            bat.highScore = Math.max(bat.highScore, score);
            if (score >= 100) {
                bat.hundreds++;
            } else if (score >= 50) {
                bat.fifties++;
            }
        }
        bat.average = a.outs == 0 ? null : round2(a.runs / (double) a.outs);
        bat.strikeRate = a.balls == 0 ? 0.0 : round2(a.runs * 100.0 / a.balls);

        PlayerStatsResponse.Bowling bowl = r.getBowling();
        bowl.innings = a.bowlingInnings.size();
        bowl.legalBalls = a.legalBalls;
        bowl.overs = (a.legalBalls / 6) + "." + (a.legalBalls % 6);
        bowl.runsConceded = a.runsConceded;
        bowl.wickets = a.wickets;
        bowl.average = a.wickets == 0 ? null : round2(a.runsConceded / (double) a.wickets);
        bowl.economy = a.legalBalls == 0 ? 0.0 : round2(a.runsConceded * 6.0 / a.legalBalls);
        int[] best = null;
        for (int[] inn : a.bowlByInnings.values()) {
            if (best == null || inn[0] > best[0] || (inn[0] == best[0] && inn[1] < best[1])) {
                best = inn;
            }
        }
        bowl.bestFigures = best == null ? null : best[0] + "/" + best[1];

        r.getFielding().catches = a.catches;
        r.getFielding().stumpings = a.stumpings;
        r.getFielding().runOuts = a.runOuts;
        return r;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    // ---------- fall of wickets ----------

    @Transactional(readOnly = true)
    public List<FallOfWicketResponse> fallOfWickets(Long inningsId) {

        requireInnings(inningsId);

        List<FallOfWicketResponse> result = new ArrayList<>();
        int score = 0;
        int wickets = 0;

        for (BallDelivery d : deliveryRepository.findByInningsIdOrderByDeliveryNumberAsc(inningsId)) {
            score += d.getTotalRuns();

            boolean teamWicket = d.isWicket() && d.getDismissedPlayer() != null
                    && !"RETIRED_HURT".equalsIgnoreCase(d.getDismissalType());
            if (teamWicket) {
                wickets++;
                int balls = d.getLegalBallsBefore() + (d.isLegalDelivery() ? 1 : 0);
                result.add(new FallOfWicketResponse(wickets, score,
                        (balls / 6) + "." + (balls % 6),
                        d.getDismissedPlayer().getId(), d.getDismissedPlayer().getName(),
                        d.getDismissalType()));
            }
        }
        return result;
    }

    // ---------- partnerships ----------

    @Transactional(readOnly = true)
    public List<PartnershipResponse> partnerships(Long inningsId) {

        requireInnings(inningsId);

        List<PartnershipResponse> result = new ArrayList<>();
        PartnershipResponse current = null;
        Set<Long> currentPair = null;
        int wickets = 0;

        for (BallDelivery d : deliveryRepository.findByInningsIdOrderByDeliveryNumberAsc(inningsId)) {

            Player s = d.getStrikerBefore();
            Player n = d.getNonStrikerBefore();
            Set<Long> pair = Set.of(s.getId(), n.getId());

            if (current == null || !pair.equals(currentPair)) {
                current = new PartnershipResponse();
                current.setBatter1Id(s.getId());
                current.setBatter1Name(s.getName());
                current.setBatter2Id(n.getId());
                current.setBatter2Name(n.getName());
                currentPair = pair;
                result.add(current);
            }

            if (!d.isDead()) {
                int extras = d.getTotalRuns() - d.getBatRuns() - d.getPenaltyRuns();
                if (d.getStriker().getId().equals(current.getBatter1Id())) {
                    current.setBatter1Runs(current.getBatter1Runs() + d.getBatRuns());
                } else {
                    current.setBatter2Runs(current.getBatter2Runs() + d.getBatRuns());
                }
                current.setExtras(current.getExtras() + extras);
                current.setRuns(current.getRuns() + d.getBatRuns() + extras);
                if (d.isLegalDelivery()) {
                    current.setBalls(current.getBalls() + 1);
                }
            }

            if (d.isWicket() && d.getDismissedPlayer() != null) {
                current.setEndedBy(d.getDismissalType());
                if (!"RETIRED_HURT".equalsIgnoreCase(d.getDismissalType())) {
                    wickets++;
                    current.setWicket(wickets);
                }
            }
        }
        return result;
    }

    private Innings requireInnings(Long inningsId) {
        return inningsRepository.findById(inningsId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Innings not found with ID: " + inningsId));
    }
}
