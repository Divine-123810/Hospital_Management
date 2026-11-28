package org.example.healthcare.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.healthcare.service.AutomationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@EnableScheduling
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.automation.enabled", havingValue = "true", matchIfMissing = true)
public class AppointmentAutomationJob {

    private final AutomationService automationService;

    @Scheduled(fixedDelayString = "${app.automation.interval:PT15M}", initialDelayString = "${app.automation.initial-delay:PT1M}")
    public void run() {
        try {
            AutomationService.AutomationResult result = automationService.runOnce();
            if (result.markedNoShow() + result.expiredRequests() + result.expiredOffers() > 0) {
                log.info("Automation: {}", result);
            }
        } catch (RuntimeException e) {
            log.error("Automation run failed", e);
        }
    }
}
