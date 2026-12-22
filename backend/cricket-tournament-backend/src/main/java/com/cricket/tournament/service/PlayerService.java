package com.cricket.tournament.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cricket.tournament.dto.PlayerRequest;
import com.cricket.tournament.dto.PlayerResponse;
import com.cricket.tournament.entity.Player;
import com.cricket.tournament.util.PlayerRoles;
import com.cricket.tournament.entity.Team;
import com.cricket.tournament.exception.ResourceNotFoundException;
import com.cricket.tournament.repository.PlayerRepository;
import com.cricket.tournament.repository.TeamRepository;

@Service
public class PlayerService {

    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;

    private final com.cricket.tournament.repository.InningsRepository inningsRepository;
    private final com.cricket.tournament.repository.BallDeliveryRepository deliveryRepository;

    public PlayerService(
            PlayerRepository playerRepository,
            TeamRepository teamRepository,
            com.cricket.tournament.repository.InningsRepository inningsRepository,
            com.cricket.tournament.repository.BallDeliveryRepository deliveryRepository) {

        this.playerRepository = playerRepository;
        this.teamRepository = teamRepository;
        this.inningsRepository = inningsRepository;
        this.deliveryRepository = deliveryRepository;
    }

    // Register a player under an existing team
    @Transactional
    public PlayerResponse createPlayer(Long teamId, PlayerRequest request) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Team not found with ID: " + teamId));

        Player player = new Player();

        player.setName(request.getName().trim());
        String role = PlayerRoles.normalize(request.getRole());

        if (!PlayerRoles.isValid(role)) {
            throw new IllegalArgumentException(
                    "Player role must be one of: BATTER, BOWLER, ALL_ROUNDER, WICKET_KEEPER");
        }

        player.setRole(role);
        player.setCanBowl(request.isCanBowl());
        player.setBattingStyle(
                PlayerRoles.toToken(request.getBattingStyle()));

        String bowlingStyle = request.getBowlingStyle();

        player.setBowlingStyle(
                bowlingStyle == null || bowlingStyle.isBlank()
                        ? null
                        : PlayerRoles.toToken(bowlingStyle));

        player.setTeam(team);

        Player savedPlayer = playerRepository.save(player);

        return convertToResponse(savedPlayer);
    }

    // Edit a player's details (the team cannot be changed).
    @Transactional
    public PlayerResponse updatePlayer(Long playerId, PlayerRequest request) {

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Player not found with ID: " + playerId));

        String role = PlayerRoles.normalize(request.getRole());
        if (!PlayerRoles.isValid(role)) {
            throw new IllegalArgumentException(
                    "Player role must be one of: BATTER, BOWLER, ALL_ROUNDER, WICKET_KEEPER");
        }

        // A player at the crease or bowling in an innings must not change role.
        if (!role.equals(player.getRole())
                && (inningsRepository.existsByPlayerInvolved(playerId))) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT,
                    "The role of a player who has played cannot be changed");
        }

        player.setName(request.getName().trim());
        player.setRole(role);
        player.setCanBowl(request.isCanBowl());
        player.setBattingStyle(PlayerRoles.toToken(request.getBattingStyle()));
        String bowlingStyle = request.getBowlingStyle();
        player.setBowlingStyle(bowlingStyle == null || bowlingStyle.isBlank()
                ? null : PlayerRoles.toToken(bowlingStyle));

        return convertToResponse(playerRepository.save(player));
    }

    // Delete a player who has not taken part in any match.
    @Transactional
    public void deletePlayer(Long playerId) {

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Player not found with ID: " + playerId));

        if (deliveryRepository.existsByPlayerInvolved(playerId)
                || inningsRepository.existsByPlayerInvolved(playerId)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT,
                    "A player who has played in a match cannot be deleted");
        }

        playerRepository.delete(player);
    }

    // Retrieve all players belonging to a particular team
    @Transactional(readOnly = true)
    public List<PlayerResponse> getPlayersByTeam(Long teamId) {

        if (!teamRepository.existsById(teamId)) {
            throw new ResourceNotFoundException(
                    "Team not found with ID: " + teamId);
        }

        return playerRepository.findByTeamId(teamId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Retrieve a player by ID
    @Transactional(readOnly = true)
    public PlayerResponse getPlayerById(Long playerId) {

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Player not found with ID: " + playerId));

        return convertToResponse(player);
    }

    // Convert a Player entity into a PlayerResponse DTO
    private PlayerResponse convertToResponse(Player player) {

        return new PlayerResponse(
                player.getId(),
                player.getName(),
                player.getRole(),
                player.getBattingStyle(),
                player.getBowlingStyle(),
                player.getTeam().getId(),
                player.getTeam().getName(),
                player.bowls()
        );
    }
}