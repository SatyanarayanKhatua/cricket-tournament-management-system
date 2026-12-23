package com.cricket.tournament.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.cricket.tournament.dto.CommentRequest;
import com.cricket.tournament.dto.CommentResponse;
import com.cricket.tournament.service.CommentService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/matches/{matchId}/comments")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    // Public, read-only
    @GetMapping
    public List<CommentResponse> list(@PathVariable Long matchId) {
        return commentService.list(matchId);
    }

    // Scorer or admin; goes out on the live stream at once
    @PostMapping
    public CommentResponse add(@PathVariable Long matchId, @Valid @RequestBody CommentRequest request) {
        return commentService.add(matchId, request.getText());
    }
}
