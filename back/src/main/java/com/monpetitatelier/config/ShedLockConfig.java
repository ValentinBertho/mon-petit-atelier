package com.monpetitatelier.config;

import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.provider.jdbctemplate.JdbcTemplateLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.time.Duration;

/**
 * Distributed locking for scheduled tasks (ShedLock).
 *
 * Without this, every backend instance would run every {@code @Scheduled} job simultaneously,
 * sending duplicate reminder emails and double-processing the email queue / GDPR anonymization.
 * ShedLock grabs a row-level lock in the {@code shedlock} table so each job runs on at most one
 * instance. {@code defaultLockAtMostFor} is a safety net if an instance dies mid-job.
 */
@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "PT10M")
public class ShedLockConfig {

    @Bean
    public LockProvider lockProvider(DataSource dataSource) {
        return new JdbcTemplateLockProvider(
                JdbcTemplateLockProvider.Configuration.builder()
                        .withJdbcTemplate(new JdbcTemplate(dataSource))
                        .usingDbTime() // use DB clock to avoid clock-drift between instances
                        .build()
        );
    }
}
