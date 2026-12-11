package com.monpetitatelier.config;

import com.monpetitatelier.security.ImpersonationGuardInterceptor;
import com.monpetitatelier.security.ModuleAccessInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class ModuleInterceptorConfig implements WebMvcConfigurer {

    private final ModuleAccessInterceptor moduleAccessInterceptor;
    private final ImpersonationGuardInterceptor impersonationGuardInterceptor;
    private final com.monpetitatelier.security.StaffActivityInterceptor staffActivityInterceptor;
    private final com.monpetitatelier.security.AppVersionInterceptor appVersionInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Enregistré en premier, sur TOUTES les routes : un chemin bloqué en usurpation doit être
        // refusé avant tout autre contrôle, quel que soit le module actif.
        registry.addInterceptor(impersonationGuardInterceptor)
                .addPathPatterns("/**")
                .order(0);

        registry.addInterceptor(moduleAccessInterceptor)
                .addPathPatterns("/garages/**")
                .order(1);

        registry.addInterceptor(staffActivityInterceptor)
                .addPathPatterns("/**")
                .order(2);

        registry.addInterceptor(appVersionInterceptor)
                .addPathPatterns("/**")
                .order(3);
    }
}
