package com.monpetitatelier.security;

import com.monpetitatelier.service.admin.AppVersionRecorder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDate;

/** Lit l'en-tête X-App-Version envoyé par le front. Jamais pendant un « voir en tant que ». */
@Component
@RequiredArgsConstructor
public class AppVersionInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-App-Version";

    private final AppVersionRecorder recorder;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String version = request.getHeader(HEADER);
        if (version == null) return true;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal && !principal.isImpersonated()) {
            recorder.touch(principal.getId(), version, LocalDate.now());
        }
        return true;
    }
}
