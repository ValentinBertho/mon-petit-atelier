package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.CounterIntakeRequest;
import com.monpetitatelier.dto.response.CounterIntakeResponse;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.security.RequiresModule;
import com.monpetitatelier.service.CounterIntakeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** « Accueil rapide » : le client est au comptoir, on ouvre un devis ou une réparation. */
@RestController
@RequestMapping("/garages/{garageId}/counter-intakes")
@RequiredArgsConstructor
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
@RequiresModule(GarageModule.COMMERCIAL)
public class CounterIntakeController {

    private final CounterIntakeService counterIntakeService;

    @PostMapping
    public ResponseEntity<CounterIntakeResponse> open(@PathVariable UUID garageId,
                                                      @Valid @RequestBody CounterIntakeRequest request) {
        CounterIntakeResponse response = counterIntakeService.open(garageId, request);
        return ResponseEntity.status(response.alreadyOpen() ? HttpStatus.OK : HttpStatus.CREATED).body(response);
    }
}
