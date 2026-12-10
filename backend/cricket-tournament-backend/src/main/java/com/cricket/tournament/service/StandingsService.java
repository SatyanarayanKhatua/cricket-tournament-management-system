package com.cricket.tournament.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cricket.tournament.entity.Innings;
import com.cricket.tournament.entity.Match;
import com.cricket.tournament.entity.Team;
import com.cricket.tournament.enums.MatchStatus;
import com.cricket.tournament.enums.ResultType;
import com.cricket.tournament.repository.InningsRepository;
import com.cricket.tournament.repository.MatchRepository;
import com.cricket.tournament.repository.TeamRepository;

/**
 * Rebuilds a tournament's points table from its matches, so it stays correct
 * when a result is reversed (undo), a match is cancelled or one is deleted.
 * Win = 2 points; tie, draw and no-result = 1 point each.
 */
@Service
public class StandingsService {

    private final TeamRepository teamRepository;
    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;

    public StandingsService(TeamRepository teamRepository,
            MatchRepository matchRepository,
            InningsRepository inningsRepository) {
        this.teamRepository = teamRepository;
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
    }

    @Transactional
    public void recalculate(Long tournamentId) {

        for (Team t : teamRepository.findByTournamentId(tournamentId)) {
            t.setMatchesPlayed(0);
            t.setMatchesWon(0);
            t.setMatchesLost(0);
            t.setMatchesTied(0);
            t.setMatchesDrawn(0);
            t.setNoResults(0);
            t.setPoints(0);
            t.setRunsScored(0);
            t.setBallsFaced(0);
            t.setRunsConceded(0);
            t.setBallsBowled(0);
        }

        for (Match m : matchRepository.findByTournamentId(tournamentId)) {
            if (m.getStatus() == MatchStatus.COMPLETED) {
                applyResult(m);
            } else if (m.getStatus() == MatchStatus.CANCELLED
                    && inningsRepository.existsByMatchId(m.getId())) {
                // Abandoned after play began: a no-result.
                for (Team t : new Team[] {m.getTeam1(), m.getTeam2()}) {
                    t.setMatchesPlayed(t.getMatchesPlayed() + 1);
                    t.setNoResults(t.getNoResults() + 1);
                    t.setPoints(t.getPoints() + 1);
                }
            }
        }
    }

    private void applyResult(Match match) {

        Team t1 = match.getTeam1();
        Team t2 = match.getTeam2();
        Team winner = match.getWinner();

        t1.setMatchesPlayed(t1.getMatchesPlayed() + 1);
        t2.setMatchesPlayed(t2.getMatchesPlayed() + 1);

        if (winner != null) {
            Team won = winner.getId().equals(t1.getId()) ? t1 : t2;
            Team lost = won == t1 ? t2 : t1;
            won.setMatchesWon(won.getMatchesWon() + 1);
            won.setPoints(won.getPoints() + 2);
            lost.setMatchesLost(lost.getMatchesLost() + 1);
        } else if (match.getResultType() == ResultType.DRAW) {
            for (Team t : new Team[] {t1, t2}) {
                t.setMatchesDrawn(t.getMatchesDrawn() + 1);
                t.setPoints(t.getPoints() + 1);
            }
        } else {
            for (Team t : new Team[] {t1, t2}) {
                t.setMatchesTied(t.getMatchesTied() + 1);
                t.setPoints(t.getPoints() + 1);
            }
        }

        // Net run rate inputs: the two main innings of limited-overs matches.
        // An all-out innings counts as the full overs quota.
        if (!"TEST".equalsIgnoreCase(match.getFormat())) {
            List<Innings> innings =
                    inningsRepository.findByMatchIdOrderByInningsNumberAsc(match.getId());
            for (Innings i : innings) {
                if (i.getInningsNumber() > 2 || i.isSuperOver()) {
                    continue;
                }
                int balls = i.getWickets() >= Innings.MAX_WICKETS
                        && i.getOversLimit() != null
                        ? i.getOversLimit() * 6
                        : i.getLegalBalls();

                Team batting = i.getBattingTeam().getId().equals(t1.getId()) ? t1 : t2;
                Team bowling = batting == t1 ? t2 : t1;

                batting.setRunsScored(batting.getRunsScored() + i.getTotalRuns());
                batting.setBallsFaced(batting.getBallsFaced() + balls);
                bowling.setRunsConceded(bowling.getRunsConceded() + i.getTotalRuns());
                bowling.setBallsBowled(bowling.getBallsBowled() + balls);
            }
        }
    }
}
