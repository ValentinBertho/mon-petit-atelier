package com.monpetitatelier.controller;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.User;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Transactional(readOnly = true)
public class AdminController {

    private final UserRepository userRepository;
    private final GarageRepository garageRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping("/users")
    public ResponseEntity<List<Map<String, Object>>> listUsers() {
        List<User> users = userRepository.findAll();
        return ResponseEntity.ok(users.stream().map(this::mapUser).collect(Collectors.toList()));
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<Map<String, Object>> getUser(@PathVariable UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        return ResponseEntity.ok(mapUser(user));
    }

    @PostMapping("/users")
    @Transactional
    public ResponseEntity<Map<String, Object>> createUser(@RequestBody Map<String, String> request) {
        User user = User.builder()
                .email(request.get("email"))
                .password(passwordEncoder.encode(request.get("password")))
                .firstName(request.get("firstName"))
                .lastName(request.get("lastName"))
                .phone(request.getOrDefault("phone", null))
                .role(UserRole.valueOf(request.getOrDefault("role", "GARAGE_OWNER")))
                .enabled(true)
                .build();

        if (request.containsKey("garageId") && request.get("garageId") != null) {
            Garage garage = garageRepository.findById(UUID.fromString(request.get("garageId")))
                    .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", request.get("garageId")));
            user.setGarage(garage);
        }

        User saved = userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapUser(saved));
    }

    @PutMapping("/users/{id}")
    @Transactional
    public ResponseEntity<Map<String, Object>> updateUser(@PathVariable UUID id, @RequestBody Map<String, String> request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        if (request.containsKey("firstName")) user.setFirstName(request.get("firstName"));
        if (request.containsKey("lastName")) user.setLastName(request.get("lastName"));
        if (request.containsKey("phone")) user.setPhone(request.get("phone"));
        if (request.containsKey("email")) user.setEmail(request.get("email"));
        if (request.containsKey("role")) user.setRole(UserRole.valueOf(request.get("role")));
        if (request.containsKey("password") && request.get("password") != null && !request.get("password").isEmpty()) {
            user.setPassword(passwordEncoder.encode(request.get("password")));
        }
        if (request.containsKey("garageId") && request.get("garageId") != null && !request.get("garageId").isEmpty()) {
            Garage garage = garageRepository.findById(UUID.fromString(request.get("garageId")))
                    .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", request.get("garageId")));
            user.setGarage(garage);
        }

        User saved = userRepository.save(user);
        return ResponseEntity.ok(mapUser(saved));
    }

    @PatchMapping("/users/{id}/toggle-status")
    @Transactional
    public ResponseEntity<Map<String, Object>> toggleUserStatus(@PathVariable UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        user.setEnabled(!user.isEnabled());
        User saved = userRepository.save(user);
        return ResponseEntity.ok(mapUser(saved));
    }

    @DeleteMapping("/users/{id}")
    @Transactional
    public ResponseEntity<Void> deleteUser(@PathVariable UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        userRepository.delete(user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/garages")
    public ResponseEntity<List<Map<String, Object>>> listGarages() {
        List<Garage> garages = garageRepository.findAll();
        return ResponseEntity.ok(garages.stream().map(g -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", g.getId());
            map.put("name", g.getName());
            map.put("slug", g.getSlug());
            map.put("city", g.getCity());
            map.put("active", g.isActive());
            map.put("garageType", g.getGarageType() != null ? g.getGarageType().name() : "AUTO");
            map.put("subscriptionPlan", g.getSubscriptionPlan());
            return map;
        }).collect(Collectors.toList()));
    }

    private Map<String, Object> mapUser(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("email", user.getEmail());
        map.put("firstName", user.getFirstName());
        map.put("lastName", user.getLastName());
        map.put("phone", user.getPhone());
        map.put("role", user.getRole().name());
        map.put("enabled", user.isEnabled());
        map.put("garageId", user.getGarage() != null ? user.getGarage().getId() : null);
        map.put("garageName", user.getGarage() != null ? user.getGarage().getName() : null);
        map.put("createdAt", user.getCreatedAt());
        return map;
    }
}
