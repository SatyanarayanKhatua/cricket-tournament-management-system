package com.cricket.tournament.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class RevisedTargetRequest {

    @NotNull(message = "Target is required")
    @Min(value = 1, message = "Target must be at least 1")
    private Integer target;

    public Integer getTarget() { return target; }
    public void setTarget(Integer target) { this.target = target; }
}
