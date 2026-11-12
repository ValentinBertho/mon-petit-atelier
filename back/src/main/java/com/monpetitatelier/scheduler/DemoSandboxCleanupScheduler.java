package com.monpetitatelier.scheduler;

import com.monpetitatelier.service.DemoSandboxService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Supprime toutes les 15 minutes les ateliers d'essai arrivés à échéance. */
@Component
@RequiredArgsConstructor
public class DemoSandboxCleanupScheduler {

    private final DemoSandboxService demoSandboxService;

    @Scheduled(cron = "${app.demo-sandbox.cleanup-cron:0 7/15 * * * *}")
    @SchedulerLock(name = "deleteExpiredDemoSandboxes", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void deleteExpiredDemoSandboxes() {
        demoSandboxService.deleteExpired();
    }
}
