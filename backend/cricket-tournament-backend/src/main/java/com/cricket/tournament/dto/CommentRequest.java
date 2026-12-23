package com.cricket.tournament.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CommentRequest {

    @NotBlank(message = "The comment cannot be empty")
    @Size(max = 500, message = "The comment can be at most 500 characters")
    private String text;

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
}
