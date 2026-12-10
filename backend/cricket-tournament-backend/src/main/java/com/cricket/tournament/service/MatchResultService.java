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

@Service
public class MatchResultService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;

    public MatchResultService(
            MatchRepository matchRepository,
            InningsRepository inningsRepository) {

        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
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

        if (innings.getInningsNumber() == 2) {
            return calculateAndSaveResult(match.getId());
        }

        return match;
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

        int firstScore = firstInnings.getTotalRuns();
        int secondScore = secondInnings.getTotalRuns();

        if (secondScore > firstScore) {
            int wicketsRemaining = Innings.MAX_WICKETS - secondInnings.getWickets();
            finish(match, secondInnings.getBattingTeam(),
                    ResultType.WON_BY_WICKETS,
                    secondInnings.getBattingTeam().getName()
                            + " won by " + wicketsRemaining + " wickets");
        } else if (firstScore > secondScore) {
            finish(match, firstInnings.getBattingTeam(),
                    ResultType.WON_BY_RUNS,
                    firstInnings.getBattingTeam().getName()
                            + " won by " + (firstScore - secondScore) + " runs");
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

        // Innings victory: the side batting first has batted twice and is
        // still behind the other side's single innings.
        if (isDone(i1) && isDone(i2) && isDone(i3)) {
            int firstTeamTotal = i1.getTotalRuns() + i3.getTotalRuns();

            if (firstTeamTotal < i2.getTotalRuns()) {
                Team winner = i2.getBattingTeam();
                finish(match, winner, ResultType.WON_BY_INNINGS_AND_RUNS,
                        winner.getName() + " won by an innings and "
                                + (i2.getTotalRuns() - firstTeamTotal) + " runs");
                return matchRepository.save(match);
            }
        }

        if (isDone(i1) && isDone(i2) && isDone(i3) && isDone(i4)) {
            int firstTeamTotal = i1.getTotalRuns() + i3.getTotalRuns();
            int secondTeamTotal = i2.getTotalRuns() + i4.getTotalRuns();

            if (secondTeamTotal > firstTeamTotal) {
                int wicketsRemaining = Innings.MAX_WICKETS - i4.getWickets();
                finish(match, i4.getBattingTeam(), ResultType.WON_BY_WICKETS,
                        i4.getBattingTeam().getName()
                                + " won by " + wicketsRemaining + " wickets");
            } else if (firstTeamTotal > secondTeamTotal) {
                finish(match, i1.getBattingTeam(), ResultType.WON_BY_RUNS,
                        i1.getBattingTeam().getName()
                                + " won by " + (firstTeamTotal - secondTeamTotal) + " runs");
            } else if (i4.isDeclared() || i4.getWickets() >= Innings.MAX_WICKETS) {
                finish(match, null, ResultType.TIE, "Match tied");
            } else {
                return match;
            }
            return matchRepository.save(match);
        }

        return match;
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

    // ---------- helpers ----------

    private void finish(Match match, Team winner, ResultType type, String summary) {
        match.setWinner(winner);
        match.setResultType(type);
        match.setResultSummary(summary);
        match.setStatus(MatchStatus.COMPLETED);

        // Update team standings.
        match.getTeam1().setMatchesPlayed(match.getTeam1().getMatchesPlayed() + 1);
        match.getTeam2().setMatchesPlayed(match.getTeam2().getMatchesPlayed() + 1);
        if (winner != null) {
            winner.setMatchesWon(winner.getMatchesWon() + 1);
        }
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
