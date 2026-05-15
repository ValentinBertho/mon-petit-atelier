package com.monpetitatelier.security;

import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("garageAccessValidator")
@RequiredArgsConstructor
public class GarageAccessValidator {

    private final UserRepository userRepository;

    public boolean hasAccess(Authentication authentication, UUID garageId) {
        if (authentication == null || !authentication.isAuthenticated() || garageId == null) return false;
        String email = authentication.getName();
        return userRepository.findByEmail(email)
                .map(user -> user.getRole() == UserRole.ADMIN
                        || (user.getGarage() != null && user.getGarage().getId().equals(garageId)))
                .orElse(false);
    }
}
