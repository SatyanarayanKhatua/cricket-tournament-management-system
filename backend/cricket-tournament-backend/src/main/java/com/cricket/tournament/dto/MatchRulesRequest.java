package com.cricket.tournament.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

// FR-21: configurable match rules (all fields optional)
public class MatchRulesRequest {

    @Positive(message = "Max overs per bowler must be greater than zero")
    private Integer maxOversPerBowler;

    private Boolean consecutiveOverRestriction;

    private Boolean superOverEnabled;

    public Boolean getSuperOverEnabled() {
        return superOverEnabled;
    }

    public void setSuperOverEnabled(Boolean superOverEnabled) {
        this.superOverEnabled = superOverEnabled;
    }

    @Size(max = 500, message = "Custom rules cannot exceed 500 characters")
    private String customRules;

    public Integer getMaxOversPerBowler() {
        return maxOversPerBowler;
    }

    public void setMaxOversPerBowler(Integer maxOversPerBowler) {
        this.maxOversPerBowler = maxOversPerBowler;
    }

    public Boolean getConsecutiveOverRestriction() {
        return consecutiveOverRestriction;
    }

    public void setConsecutiveOverRestriction(Boolean consecutiveOverRestriction) {
        this.consecutiveOverRestriction = consecutiveOverRestriction;
    }

    public String getCustomRules() {
        return customRules;
    }

    public void setCustomRules(String customRules) {
        this.customRules = customRules;
    }
}
