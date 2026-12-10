package com.monpetitatelier.security;

import com.monpetitatelier.service.admin.StaffActivityRecorder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDate;

/**
 * Compte un jour d'activité pour le gérant ou le mécanicien qui appelle l'API. Jamais pour une
 * session « voir en tant que » : l'admin qui regarde un atelier ne le rend pas actif.
 */
@Component
@RequiredArgsConstructor
public class StaffActivityInterceptor implements HandlerInterceptor {

    private final StaffActivityRecorder recorder;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal
                && !principal.isImpersonated() && isWorkshopStaff(principal)) {
            recorder.touch(principal.getId(), LocalDate.now());
        }
        return true;
    }

    private static boolean isWorkshopStaff(UserPrincipal principal) {
        return principal.getAuthorities().stream().anyMatch(a ->
                "ROLE_GARAGE_OWNER".equals(a.getAuthority()) || "ROLE_MECHANIC".equals(a.getAuthority()));
    }
}
