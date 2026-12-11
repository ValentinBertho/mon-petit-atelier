package com.monpetitatelier.scheduler;

import com.monpetitatelier.service.admin.ErrorAlertService;
import com.monpetitatelier.service.admin.FollowUpAutomationService;
import com.monpetitatelier.service.admin.KpiHistoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Tâches du lot « Croissance » de l'admin : relances automatiques, historique, alertes. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminGrowthScheduler {

    private final FollowUpAutomationService followUpAutomationService;
    private final KpiHistoryService kpiHistoryService;
    private final ErrorAlertService errorAlertService;

    @Scheduled(cron = "0 15 10 * * *")
    @SchedulerLock(name = "runAutomaticFollowUps", lockAtMostFor = "PT15M", lockAtLeastFor = "PT30S")
    public void runAutomaticFollowUps() {
        int sent = followUpAutomationService.run();
        if (sent > 0) log.info("[RELANCES AUTO] {} e-mail(s) envoyé(s)", sent);
    }

    @Scheduled(cron = "0 30 6 * * MON")
    @SchedulerLock(name = "freezeWeeklyKpis", lockAtMostFor = "PT15M", lockAtLeastFor = "PT30S")
    public void freezeWeeklyKpis() {
        kpiHistoryService.freezeMissing(LocalDate.now());
    }

    @Scheduled(fixedDelay = 300_000, initialDelay = 120_000)
    @SchedulerLock(name = "sendErrorAlerts", lockAtMostFor = "PT4M", lockAtLeastFor = "PT30S")
    public void sendErrorAlerts() {
        errorAlertService.check(LocalDateTime.now());
    }
}
