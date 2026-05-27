package com.monpetitatelier.security;

import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.exception.ModuleNotEnabledException;
import com.monpetitatelier.repository.GarageModuleRepository;
import com.monpetitatelier.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class ModuleAccessInterceptor implements HandlerInterceptor {

    private static final Pattern GARAGE_ID_PATTERN = Pattern.compile("/garages/([0-9a-fA-F-]{36})");

    private final GarageModuleRepository garageModuleRepository;
    private final UserRepository userRepository;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        RequiresModule annotation = handlerMethod.getMethodAnnotation(RequiresModule.class);
        if (annotation == null) {
            annotation = handlerMethod.getBeanType().getAnnotation(RequiresModule.class);
        }
        if (annotation == null) {
            return true;
        }

        GarageModule requiredModule = annotation.value();
        UUID garageId = extractGarageId(request);

        if (garageId == null) {
            return true;
        }

        if (!garageModuleRepository.existsByGarageIdAndModuleAndEnabledTrue(garageId, requiredModule)) {
            throw new ModuleNotEnabledException(requiredModule.name());
        }

        return true;
    }

    private UUID extractGarageId(HttpServletRequest request) {
        Matcher matcher = GARAGE_ID_PATTERN.matcher(request.getRequestURI());
        if (matcher.find()) {
            try {
                return UUID.fromString(matcher.group(1));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()) {
            return userRepository.findByEmail(auth.getName())
                    .filter(u -> u.getRole() != UserRole.ADMIN && u.getGarage() != null)
                    .map(u -> u.getGarage().getId())
                    .orElse(null);
        }

        return null;
    }
}
