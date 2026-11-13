package com.monpetitatelier.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import com.monpetitatelier.util.DemoSandbox;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;

import java.lang.reflect.Method;

/**
 * Capture les exceptions levées dans les méthodes @Async dont le type de retour est void.
 * Sans ce handler, les exceptions sont silencieusement ignorées par Spring.
 */
@Configuration
@Slf4j
public class AsyncConfig implements AsyncConfigurer {

    /**
     * Appliqué par Spring Boot à l'exécuteur des méthodes @Async : un e-mail envoyé en tâche de
     * fond depuis une session d'essai sait encore qu'il vient d'une session d'essai.
     */
    @Bean
    public TaskDecorator demoSandboxTaskDecorator() {
        return DemoSandbox::propagate;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return new LoggingAsyncUncaughtExceptionHandler();
    }

    private static class LoggingAsyncUncaughtExceptionHandler implements AsyncUncaughtExceptionHandler {
        @Override
        public void handleUncaughtException(Throwable ex, Method method, Object... params) {
            log.error("[ASYNC] Exception non gérée dans {}.{}(): {}",
                    method.getDeclaringClass().getSimpleName(),
                    method.getName(),
                    ex.getMessage(),
                    ex);
        }
    }
}
