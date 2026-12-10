package com.cricket.tournament.controller;

import com.cricket.tournament.dto.BallDeliveryRequest;
import com.cricket.tournament.dto.BallDeliveryResponse;
import com.cricket.tournament.service.BallDeliveryService;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/innings/{inningsId}/deliveries")
public class BallDeliveryController {

    private final BallDeliveryService ballDeliveryService;

    public BallDeliveryController(
            BallDeliveryService ballDeliveryService) {
        this.ballDeliveryService = ballDeliveryService;
    }

    // Record a delivery
    @PostMapping
    public BallDeliveryResponse recordDelivery(
            @PathVariable Long inningsId,
            @Valid @RequestBody BallDeliveryRequest request) {

        return ballDeliveryService.recordDelivery(
                inningsId, request);
    }

    // Retrieve all deliveries for an innings
    @GetMapping
    public org.springframework.http.ResponseEntity<List<BallDeliveryResponse>> getDeliveries(
            @PathVariable Long inningsId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {

        return com.cricket.tournament.util.PageUtil.respond(
                ballDeliveryService.getDeliveries(inningsId), page, size);
    }

    // Undo the most recent delivery (to correct a mistake, undo and re-enter)
    @DeleteMapping("/last")
    public BallDeliveryResponse undoLastDelivery(
            @PathVariable Long inningsId) {

        return ballDeliveryService.undoLastDelivery(inningsId);
    }

}

