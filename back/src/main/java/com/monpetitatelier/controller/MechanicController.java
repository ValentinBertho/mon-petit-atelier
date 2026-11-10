package com.monpetitatelier.controller;

import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.VerificationToken;
import com.monpetitatelier.entity.enums.TokenType;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.UserRepository;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.VerificationTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/mechanics")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class MechanicController {

    private final UserRepository userRepository;
    private final GarageRepository garageRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationTokenService verificationTokenService;
    private final EmailService emailService;

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> listMechanics(@PathVariable UUID garageId) {
        List<User> mechanics = userRepository.findByGarageIdAndRole(garageId, UserRole.MECHANIC);
        return ResponseEntity.ok(mechanics.stream().map(this::mapMechanic).collect(Collectors.toList()));
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @PostMapping
    @Transactional
    public ResponseEntity<Map<String, Object>> addMechanic(@PathVariable UUID garageId,
                                                            @RequestBody Map<String, String> request) {
        var garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        // Check email not already taken
        if (userRepository.findByEmail(request.get("email")).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Un compte avec cet email existe déjà"));
        }

        // Create mechanic with a locked temporary password — will be set via first-connection email
        String tempPassword = passwordEncoder.encode(UUID.randomUUID().toString());
        User mechanic = User.builder()
                .email(request.get("email"))
                .password(tempPassword)
                .firstName(request.get("firstName"))
                .lastName(request.get("lastName"))
                .phone(request.getOrDefault("phone", null))
                .role(UserRole.MECHANIC)
                .garage(garage)
                .enabled(true)
                .build();

        User saved = userRepository.save(mechanic);

        // Send first-connection email so the mechanic can set their own password
        VerificationToken token = verificationTokenService.createToken(saved, TokenType.FIRST_CONNECTION, 72);
        emailService.sendFirstConnectionEmail(saved.getEmail(), saved.getFirstName(), token.getToken());

        return ResponseEntity.status(HttpStatus.CREATED).body(mapMechanic(saved));
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @PatchMapping("/{id}/toggle-status")
    @Transactional
    public ResponseEntity<Map<String, Object>> toggleMechanicStatus(@PathVariable UUID garageId,
                                                                     @PathVariable UUID id) {
        User mechanic = findMechanicOfGarage(id, garageId);
        mechanic.setEnabled(!mechanic.isEnabled());
        return ResponseEntity.ok(mapMechanic(userRepository.save(mechanic)));
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteMechanic(@PathVariable UUID garageId, @PathVariable UUID id) {
        User mechanic = findMechanicOfGarage(id, garageId);
        userRepository.delete(mechanic);
        return ResponseEntity.noContent().build();
    }

    /**
     * Seul un mécanicien de cet atelier est atteignable ici. Le chargement par simple id laissait
     * désactiver ou supprimer n'importe quel compte de la plateforme — patron, autre atelier, admin.
     */
    private User findMechanicOfGarage(UUID id, UUID garageId) {
        return userRepository.findByIdAndGarageIdAndRole(id, garageId, UserRole.MECHANIC)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
    }

    private Map<String, Object> mapMechanic(User u) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", u.getId());
        map.put("email", u.getEmail());
        map.put("firstName", u.getFirstName());
        map.put("lastName", u.getLastName());
        map.put("phone", u.getPhone());
        map.put("enabled", u.isEnabled());
        map.put("createdAt", u.getCreatedAt());
        return map;
    }
}
