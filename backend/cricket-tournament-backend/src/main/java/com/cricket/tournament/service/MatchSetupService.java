package com.cricket.tournament.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.cricket.tournament.dto.MatchResponse;
import com.cricket.tournament.dto.PlayingXiRequest;
import com.cricket.tournament.dto.PlayingXiResponse;
import com.cricket.tournament.dto.SubstitutionRequest;
import com.cricket.tournament.dto.TossRequest;
import com.cricket.tournament.entity.Innings;
import com.cricket.tournament.entity.Match;
import com.cricket.tournament.entity.MatchPlayer;
import com.cricket.tournament.entity.Player;
import com.cricket.tournament.entity.Team;
import com.cricket.tournament.enums.InningsStatus;
import com.cricket.tournament.enums.MatchStatus;
import com.cricket.tournament.repository.BallDeliveryRepository;
import com.cricket.tournament.repository.InningsRepository;
import com.cricket.tournament.repository.MatchPlayerRepository;
import com.cricket.tournament.repository.MatchRepository;
import com.cricket.tournament.repository.PlayerRepository;

/** Toss, playing XI, substitutions and player of the match. */
@Service
public class MatchSetupService {

    public static final int XI_SIZE = 11;

    private final MatchRepository matchRepository;
    private final PlayerRepository playerRepository;
    private final MatchPlayerRepository matchPlayerRepository;
    private final InningsRepository inningsRepository;
    private final MatchService matchService;
    private final BallDeliveryRepository ballDeliveryRepository;

    public MatchSetupService(MatchRepository matchRepository,
            PlayerRepository playerRepository,
            MatchPlayerRepository matchPlayerRepository,
            InningsRepository inningsRepository,
            MatchService matchService,
            BallDeliveryRepository ballDeliveryRepository) {
        this.matchRepository = matchRepository;
        this.playerRepository = playerRepository;
        this.matchPlayerRepository = matchPlayerRepository;
        this.inningsRepository = inningsRepository;
        this.matchService = matchService;
        this.ballDeliveryRepository = ballDeliveryRepository;
    }

    // ---------- toss ----------

    @Transactional
    public MatchResponse recordToss(Long matchId, TossRequest request) {

        Match match = findMatch(matchId);

        if (match.getStatus() != MatchStatus.SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The toss can only be recorded before the match starts");
        }

        Long winnerId = request.getWinnerTeamId();
        Team winner;
        if (winnerId.equals(match.getTeam1().getId())) {
            winner = match.getTeam1();
        } else if (winnerId.equals(match.getTeam2().getId())) {
            winner = match.getTeam2();
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The toss winner must be one of the two teams in this match");
        }

        match.setTossWinner(winner);
        match.setTossDecision(request.getDecision());
        matchRepository.save(match);

        return matchService.getMatchById(matchId);
    }

    // ---------- playing XI ----------

    @Transactional
    public PlayingXiResponse setPlayingXi(Long matchId, PlayingXiRequest request) {

        Match match = findMatch(matchId);

        if (match.getStatus() != MatchStatus.SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The playing XI can only be set before the match starts "
                            + "(use a substitution afterwards)");
        }

        List<Player> xi1 = validateXi(match.getTeam1(), request.getTeam1PlayerIds());
        List<Player> xi2 = validateXi(match.getTeam2(), request.getTeam2PlayerIds());

        matchPlayerRepository.deleteByMatchId(matchId);
        matchPlayerRepository.flush();

        for (Player p : xi1) {
            matchPlayerRepository.save(new MatchPlayer(match, match.getTeam1(), p));
        }
        for (Player p : xi2) {
            matchPlayerRepository.save(new MatchPlayer(match, match.getTeam2(), p));
        }

        return getPlayingXi(matchId);
    }

    private List<Player> validateXi(Team team, List<Long> ids) {

        if (ids == null || ids.size() != XI_SIZE
                || new HashSet<>(ids).size() != XI_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    team.getName() + " must name exactly " + XI_SIZE + " different players");
        }

        List<Player> players = playerRepository.findAllById(ids);
        if (players.size() != XI_SIZE) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "One or more players for " + team.getName() + " were not found");
        }
        for (Player p : players) {
            if (!p.getTeam().getId().equals(team.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        p.getName() + " does not belong to " + team.getName());
            }
        }
        return players;
    }

    @Transactional(readOnly = true)
    public PlayingXiResponse getPlayingXi(Long matchId) {

        Match match = findMatch(matchId);
        List<MatchPlayer> rows = matchPlayerRepository.findByMatchId(matchId);

        return new PlayingXiResponse(!rows.isEmpty(),
                entries(rows, match.getTeam1().getId()),
                entries(rows, match.getTeam2().getId()));
    }

    private List<PlayingXiResponse.Entry> entries(List<MatchPlayer> rows, Long teamId) {
        return rows.stream()
                .filter(r -> r.getTeam().getId().equals(teamId))
                .map(r -> new PlayingXiResponse.Entry(r.getPlayer().getId(),
                        r.getPlayer().getName(), r.getPlayer().getRole(),
                        r.isPlaying(), r.getSubstituteReason()))
                .toList();
    }

    // ---------- substitutions ----------

    @Transactional
    public PlayingXiResponse substitute(Long matchId, SubstitutionRequest request) {

        Match match = findMatch(matchId);

        if (match.getStatus() != MatchStatus.LIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Substitutions are only possible while the match is live");
        }

        String reason = request.getReason().trim().toUpperCase();
        if (!reason.equals("CONCUSSION") && !reason.equals("INJURY") && !reason.equals("OTHER")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Reason must be CONCUSSION, INJURY or OTHER");
        }

        Long teamId = request.getTeamId();
        if (!teamId.equals(match.getTeam1().getId()) && !teamId.equals(match.getTeam2().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The team is not playing in this match");
        }

        if (!matchPlayerRepository.existsByMatchId(matchId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Set the playing XI before making substitutions");
        }

        MatchPlayer out = matchPlayerRepository
                .findByMatchIdAndPlayerId(matchId, request.getOutPlayerId())
                .filter(r -> r.getTeam().getId().equals(teamId) && r.isPlaying())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "The outgoing player is not in the playing XI of this team"));

        if (matchPlayerRepository.findByMatchIdAndPlayerId(matchId, request.getInPlayerId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The incoming player has already been in the XI for this match");
        }

        Player in = playerRepository.findById(request.getInPlayerId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Incoming player not found with ID: " + request.getInPlayerId()));
        if (!in.getTeam().getId().equals(teamId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The incoming player must belong to the same team");
        }

        // Someone who has already batted or bowled in this match cannot be replaced.
        Long outId = request.getOutPlayerId();
        if (ballDeliveryRepository.hasBattedOrBowledInMatch(matchId, outId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The outgoing player has already batted or bowled in this match and cannot be replaced");
        }

        // The outgoing player must not be at the crease or bowling right now.
        for (Innings innings : inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId)) {
            if (innings.getStatus() != InningsStatus.IN_PROGRESS) {
                continue;
            }
            boolean busy = (innings.getStriker() != null && innings.getStriker().getId().equals(outId))
                    || (innings.getNonStriker() != null && innings.getNonStriker().getId().equals(outId))
                    || (innings.getCurrentBowler() != null && innings.getCurrentBowler().getId().equals(outId));
            if (busy) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "The outgoing player is at the crease or bowling; retire the batter or change the bowler first");
            }
        }

        out.setPlaying(false);
        MatchPlayer incoming = new MatchPlayer(match, out.getTeam(), in);
        incoming.setSubstituteReason(reason);
        matchPlayerRepository.save(incoming);

        return getPlayingXi(matchId);
    }

    // ---------- player of the match ----------

    @Transactional
    public MatchResponse setPlayerOfTheMatch(Long matchId, Long playerId) {

        Match match = findMatch(matchId);

        if (match.getStatus() != MatchStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The player of the match can only be set once the match is completed");
        }

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Player not found with ID: " + playerId));

        Long teamId = player.getTeam().getId();
        if (!teamId.equals(match.getTeam1().getId()) && !teamId.equals(match.getTeam2().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The player did not play for either team in this match");
        }

        match.setPlayerOfTheMatch(player);
        // saving the player of the match is the scorer's last step, so it closes the result
        match.setResultLocked(true);
        matchRepository.save(match);
        return matchService.getMatchById(matchId);
    }

    /** Closes a finished match without choosing a player of the match: no ball can be undone afterwards. */
    @Transactional
    public MatchResponse finaliseResult(Long matchId) {

        Match match = findMatch(matchId);

        if (match.getStatus() != MatchStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only a completed match can be closed");
        }

        match.setResultLocked(true);
        matchRepository.save(match);
        return matchService.getMatchById(matchId);
    }

    // ---------- helpers used by scoring ----------

    /** True once a playing XI has been named for the match. */
    @Transactional(readOnly = true)
    public boolean hasPlayingXi(Long matchId) {
        return matchPlayerRepository.existsByMatchId(matchId);
    }

    /**
     * If a playing XI exists, the player must currently be in it. Substitute
     * fielders are not checked here: any squad member may field.
     */
    @Transactional(readOnly = true)
    public void requireInPlayingXi(Long matchId, Player player) {
        if (!matchPlayerRepository.existsByMatchId(matchId)) {
            return;
        }
        boolean in = matchPlayerRepository.findByMatchIdAndPlayerId(matchId, player.getId())
                .map(MatchPlayer::isPlaying).orElse(false);
        if (!in) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    player.getName() + " is not in the playing XI for this match");
        }
    }

    /** Ids of players currently in the XI (empty set when no XI was named). */
    @Transactional(readOnly = true)
    public Set<Long> playingIds(Long matchId) {
        Set<Long> ids = new HashSet<>();
        for (MatchPlayer r : matchPlayerRepository.findByMatchId(matchId)) {
            if (r.isPlaying()) {
                ids.add(r.getPlayer().getId());
            }
        }
        return ids;
    }

    private Match findMatch(Long matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Match not found with ID: " + matchId));
    }
}
