package com.cricket.tournament.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cricket.tournament.entity.MatchComment;

public interface MatchCommentRepository extends JpaRepository<MatchComment, Long> {

    List<MatchComment> findByMatchIdOrderByIdAsc(Long matchId);
}
