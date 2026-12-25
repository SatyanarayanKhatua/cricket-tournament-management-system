package com.cricket.tournament.service;

import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.cricket.tournament.dto.CommentResponse;
import com.cricket.tournament.entity.BallDelivery;
import com.cricket.tournament.entity.Innings;
import com.cricket.tournament.entity.Match;
import com.cricket.tournament.entity.MatchComment;
import com.cricket.tournament.enums.MatchStatus;
import com.cricket.tournament.repository.BallDeliveryRepository;
import com.cricket.tournament.repository.InningsRepository;
import com.cricket.tournament.repository.MatchCommentRepository;
import com.cricket.tournament.repository.MatchRepository;

/** Free-standing scorer comments that go live straight away, between balls or during a break. */
@Service
public class CommentService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallDeliveryRepository ballDeliveryRepository;
    private final MatchCommentRepository commentRepository;
    private final ApplicationEventPublisher events;

    public CommentService(MatchRepository matchRepository, InningsRepository inningsRepository,
            BallDeliveryRepository ballDeliveryRepository, MatchCommentRepository commentRepository,
            ApplicationEventPublisher events) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballDeliveryRepository = ballDeliveryRepository;
        this.commentRepository = commentRepository;
        this.events = events;
    }

    @Transactional
    public CommentResponse add(Long matchId, String text) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Match not found with ID: " + matchId));

        // A finished match stays open for comments (man of the match, man of the series)
        // until the scorer closes it.
        boolean open = match.getStatus() == MatchStatus.LIVE
                || (match.getStatus() == MatchStatus.COMPLETED && !match.isResultLocked());
        if (!open) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Comments can only be posted while the match is live or before it is closed");
        }

        String body = text == null ? "" : text.trim().replaceAll("\\s+", " ");
        if (body.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The comment cannot be empty");
        }

        // Anchor the comment after the latest ball so the feed can place it correctly.
        List<Innings> all = inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId);
        Innings latest = all.isEmpty() ? null : all.get(all.size() - 1);
        int after = latest == null ? 0 : ballDeliveryRepository
                .findTopByInningsIdOrderByDeliveryNumberDesc(latest.getId())
                .map(BallDelivery::getDeliveryNumber).orElse(0);

        MatchComment saved = commentRepository.save(
                new MatchComment(match, latest == null ? null : latest.getId(), after, body));
        events.publishEvent(new MatchChangedEvent(matchId));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> list(Long matchId) {
        return commentRepository.findByMatchIdOrderByIdAsc(matchId).stream()
                .map(CommentService::toResponse).toList();
    }

    private static CommentResponse toResponse(MatchComment c) {
        return new CommentResponse(c.getId(), c.getInningsId(), c.getAfterDeliveryNumber(),
                c.getBody(), c.getCreatedAt());
    }
}
