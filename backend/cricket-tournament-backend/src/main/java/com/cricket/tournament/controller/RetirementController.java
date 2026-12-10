package com.cricket.tournament.controller;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.cricket.tournament.dto.BallDeliveryResponse;
import com.cricket.tournament.dto.RetireRequest;
import com.cricket.tournament.service.BallDeliveryService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/innings/{inningsId}")
public class RetirementController {

    private final BallDeliveryService ballDeliveryService;

    public RetirementController(BallDeliveryService ballDeliveryService) {
        this.ballDeliveryService = ballDeliveryService;
    }

    // A batter retires hurt or retires out between balls
    @PostMapping("/retire")
    public BallDeliveryResponse retireBatter(
            @PathVariable Long inningsId,
            @Valid @RequestBody RetireRequest request) {

        return ballDeliveryService.retireBatter(inningsId, request);
    }
}
