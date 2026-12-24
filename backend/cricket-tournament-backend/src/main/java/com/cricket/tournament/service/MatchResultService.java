package com.cricket.tournament.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.cricket.tournament.entity.Innings;
import com.cricket.tournament.entity.Match;
import com.cricket.tournament.entity.Team;
import com.cricket.tournament.enums.InningsStatus;
import com.cricket.tournament.enums.MatchStatus;
import com.cricket.tournament.enums.ResultType;
import com.cricket.tournament.repository.InningsRepository;
import com.cricket.tournament.repository.MatchRepository;
import com.cricket.tournament.util.TargetCalculator;

@Service
public class MatchResultService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final StandingsService standingsService;
    private final org.springframework.context.ApplicationEventPublisher events;

    public MatchResultService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository,
            StandingsService standingsService,
            org.springframework.context.ApplicationEventPublisher events) {

        this.events = events;
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.standingsService = standingsService;
    }

    private static boolean isTest(Match match) {
        return "TEST".equalsIgnoreCase(match.getFormat());
    }

    /**
     * Called whenever an innings finishes (all out, overs bowled, target
     * reached or declared). Decides the match if the result is now known.
     */
    @Transactional
    public Match onInningsCompleted(Innings innings) {

        Match match = innings.getMatch();

        if (match.getStatus() == MatchStatus.COMPLETED) {
            return match;
        }

        if (isTest(match)) {
            return evaluateTest(match);
        }

        if (innings.isSuperOver()) {
            return innings.getInningsNumber() == 4
                    ? evaluateSuperOver(match) : match;
        }

        if (innings.getInningsNumber() == 2) {
            return calculateAndSaveResult(match.getId());
        }

        return match;
    }

    /** Decides a tied limited-overs match from its two super-over innings. */
    private Match evaluateSuperOver(Match match) {

        List<Innings> list =
                inningsRepository.findByMatchIdOrderByInningsNumberAsc(match.getId());
        Innings s1 = get(list, 3);
        Innings s2 = get(list, 4);

        if (!isDone(s1) || !isDone(s2)) {
            return match;
        }

        if (s1.getTotalRuns() == s2.getTotalRuns()) {
            finish(match, null, ResultType.TIE,
                    "Match tied (super over also tied "
                            + s1.getTotalRuns() + " each)");
        } else {
            Innings better = s1.getTotalRuns() > s2.getTotalRuns() ? s1 : s2;
            Innings other = better == s1 ? s2 : s1;
            finish(match, better.getBattingTeam(), ResultType.WON_BY_SUPER_OVER,
                    better.getBattingTeam().getName() + " won the super over ("
                            + better.getTotalRuns() + "/" + better.getWickets()
                            + " to " + other.getTotalRuns() + "/"
                            + other.getWickets() + ")");
        }
        return matchRepository.save(match);
    }

    /** Result of a limited-overs match; both innings must be completed. */
    @Transactional
    public Match calculateAndSaveResult(Long matchId) {

        Match match = findMatch(matchId);

        if (match.getStatus() == MatchStatus.COMPLETED) {
            return match;
        }

        if (isTest(match)) {
            Match evaluated = evaluateTest(match);
            if (evaluated.getStatus() != MatchStatus.COMPLETED) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "The Test match is not decided yet");
            }
            return evaluated;
        }

        List<Innings> inningsList =
                inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId);

        Innings firstInnings = find(inningsList, 1, "First innings not found");
        Innings secondInnings = find(inningsList, 2, "Second innings not found");

        if (firstInnings.getStatus() != InningsStatus.COMPLETED
                || secondInnings.getStatus() != InningsStatus.COMPLETED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Both innings must be completed before calculating the result");
        }

        int secondScore = secondInnings.getTotalRuns();

        // Par score: the first innings total, scaled if the second innings
        // was shortened (see TargetCalculator).
        int par = TargetCalculator.par(firstInnings, secondInnings);
        String revised = par != firstInnings.getTotalRuns()
                ? " (revised target " + (par + 1) + ")" : "";

        if (secondScore > par) {
            int wicketsRemaining = Innings.MAX_WICKETS - secondInnings.getWickets();
            finish(match, secondInnings.getBattingTeam(),
                    ResultType.WON_BY_WICKETS,
                    secondInnings.getBattingTeam().getName()
                            + " won by " + wicketsRemaining + " wickets" + revised);
        } else if (secondScore < par) {
            finish(match, firstInnings.getBattingTeam(),
                    ResultType.WON_BY_RUNS,
                    firstInnings.getBattingTeam().getName()
                            + " won by " + (par - secondScore) + " runs" + revised);
        } else if (match.isSuperOverEnabled()) {
            // Tied: the match stays live until the super over is played.
            return match;
        } else {
            finish(match, null, ResultType.TIE, "Match tied");
        }

        return matchRepository.save(match);
    }

    /**
     * Test result rules (no follow-on): team totals are innings 1+3 for the
     * team batting first and 2+4 for the other side.
     */
    private Match evaluateTest(Match match) {

        List<Innings> list =
                inningsRepository.findByMatchIdOrderByInningsNumberAsc(match.getId());

        Innings i1 = get(list, 1);
        Innings i2 = get(list, 2);
        Innings i3 = get(list, 3);
        Innings i4 = get(list, 4);

        // Innings victory: one side has batted twice (innings 1+3, or 2+3
        // after a follow-on) and is still behind the other side's one innings.
        if (isDone(i1) && isDone(i2) && isDone(i3)) {
            Team twice = i3.getBattingTeam();
            Innings once = twice.getId().equals(i1.getBattingTeam().getId()) ? i2 : i1;
            int twiceTotal = teamTotal(list, twice);

            if (twiceTotal < once.getTotalRuns()) {
                Team winner = once.getBattingTeam();
                finish(match, winner, ResultType.WON_BY_INNINGS_AND_RUNS,
                        winner.getName() + " won by an innings and "
                                + (once.getTotalRuns() - twiceTotal) + " runs");
                return matchRepository.save(match);
            }
        }

        if (isDone(i1) && isDone(i2) && isDone(i3) && isDone(i4)) {
            Team chasing = i4.getBattingTeam();
            Team other = chasing.getId().equals(i1.getBattingTeam().getId())
                    ? i2.getBattingTeam() : i1.getBattingTeam();
            int chasingTotal = teamTotal(list, chasing);
            int otherTotal = teamTotal(list, other);

            if (chasingTotal > otherTotal) {
                int wicketsRemaining = Innings.MAX_WICKETS - i4.getWickets();
                finish(match, chasing, ResultType.WON_BY_WICKETS,
                        chasing.getName()
                                + " won by " + wicketsRemaining + " wickets");
            } else if (otherTotal > chasingTotal) {
                finish(match, other, ResultType.WON_BY_RUNS,
                        other.getName()
                                + " won by " + (otherTotal - chasingTotal) + " runs");
            } else if (i4.isDeclared() || i4.getWickets() >= Innings.MAX_WICKETS) {
                finish(match, null, ResultType.TIE, "Match tied");
            } else {
                return match;
            }
            return matchRepository.save(match);
        }

        return match;
    }

    private static int teamTotal(List<Innings> list, Team team) {
        return list.stream()
                .filter(i -> i.getBattingTeam().getId().equals(team.getId()))
                .mapToInt(Innings::getTotalRuns)
                .sum();
    }

    /**
     * Lead needed to enforce the follow-on (Law 14.1): 200 runs in a match of
     * 5 days or more, 150 for 3-4 days, 100 for 2 days, 75 for 1 day.
     */
    public static int followOnLead(Integer scheduledDays) {
        int days = scheduledDays == null ? 5 : scheduledDays;
        if (days >= 5) {
            return 200;
        }
        if (days >= 3) {
            return 150;
        }
        return days == 2 ? 100 : 75;
    }

    /**
     * The side that batted first may make the other side bat again if it
     * leads by enough runs (see followOnLead) after the first two innings.
     */
    @Transactional
    public Match enforceFollowOn(Long matchId) {

        Match match = findMatch(matchId);

        if (!isTest(match)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only Test matches have a follow-on");
        }

        List<Innings> list =
                inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId);
        Innings i1 = get(list, 1);
        Innings i2 = get(list, 2);

        if (match.getStatus() != MatchStatus.LIVE || !isDone(i1) || !isDone(i2)
                || get(list, 3) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The follow-on can only be enforced after the second innings and before the third starts");
        }

        if (match.isFollowOnEnforced()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The follow-on has already been enforced");
        }

        int lead = i1.getTotalRuns() - i2.getTotalRuns();
        int required = followOnLead(match.getScheduledDays());
        if (lead < required) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The follow-on needs a lead of at least " + required
                            + " runs (current lead: " + lead + ")");
        }

        match.setFollowOnEnforced(true);
        return matchRepository.save(match);
    }

    /** Ends a Test match with no result on the field (time ran out). */
    @Transactional
    public Match declareDraw(Long matchId) {

        Match match = findMatch(matchId);

        if (!isTest(match)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only Test matches can be drawn");
        }

        if (match.getStatus() != MatchStatus.LIVE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only a match that is in progress can be drawn");
        }

        // Whatever innings is still in progress ends with the match.
        for (Innings innings :
                inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId)) {
            if (innings.getStatus() == InningsStatus.IN_PROGRESS) {
                innings.setStatus(InningsStatus.COMPLETED);
                innings.setBowlerSelectionRequired(false);
                inningsRepository.save(innings);
            }
        }

        finish(match, null, ResultType.DRAW, "Match drawn");

        return matchRepository.save(match);
    }

    /** Abandons a scheduled or live match with no result (e.g. rain, forfeit). */
    @Transactional
    public Match cancelMatch(Long matchId, String reason, String authorisedBy) {

        Match match = findMatch(matchId);

        if (match.getStatus() != MatchStatus.SCHEDULED
                && match.getStatus() != MatchStatus.LIVE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only a scheduled or live match can be cancelled");
        }

        for (Innings innings :
                inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId)) {
            if (innings.getStatus() == InningsStatus.IN_PROGRESS) {
                innings.setStatus(InningsStatus.COMPLETED);
                innings.setBowlerSelectionRequired(false);
                inningsRepository.save(innings);
            }
        }

        match.setStatus(MatchStatus.CANCELLED);
        match.setWinner(null);
        match.setResultType(null);
        match.setResultSummary(reason == null || reason.isBlank()
                ? "Match cancelled"
                : "Match cancelled: " + reason.trim());
        match.setCancelReason(reason == null || reason.isBlank() ? null : reason.trim());
        match.setCancelledBy(authorisedBy);

        matchRepository.save(match);
        // A match cancelled after play began counts as a no-result.
        standingsService.recalculate(match.getTournament().getId());
        events.publishEvent(new MatchChangedEvent(match.getId()));
        return match;
    }

    // ---------- helpers ----------

    private void finish(Match match, Team winner, ResultType type, String summary) {
        match.setWinner(winner);
        match.setResultType(type);
        match.setResultSummary(summary);
        match.setStatus(MatchStatus.COMPLETED);

        standingsService.recalculate(match.getTournament().getId());
        events.publishEvent(new MatchChangedEvent(match.getId()));
    }

    private Match findMatch(Long matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Match not found with ID: " + matchId));
    }

    private static Innings get(List<Innings> list, int number) {
        return list.stream()
                .filter(i -> i.getInningsNumber() == number)
                .findFirst()
                .orElse(null);
    }

    private static Innings find(List<Innings> list, int number, String message) {
        Innings innings = get(list, number);
        if (innings == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, message);
        }
        return innings;
    }

    private static boolean isDone(Innings innings) {
        return innings != null && innings.getStatus() == InningsStatus.COMPLETED;
    }
}
