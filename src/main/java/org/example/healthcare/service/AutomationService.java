package org.example.healthcare.service;

import org.example.healthcare.entity.Appointment;
import org.example.healthcare.entity.Appointment.AppointmentStatus;
import org.example.healthcare.entity.AuditLog.AuditAction;
import org.example.healthcare.repository.AppointmentRepository;
import org.example.healthcare.repository.PasswordResetTokenRepository;
import org.example.healthcare.repository.RefreshTokenRepository;
import org.example.healthcare.repository.RevokedAccessTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AutomationService {

    public record AutomationResult(LocalDateTime ranAt, int markedNoShow, int expiredRequests, int expiredOffers,
                                   int purgedTokens) {
    }

    private final AppointmentRepository appointmentRepository;
    private final WaitingListService waitingListService;
    private final RevokedAccessTokenRepository revokedAccessTokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final AuditService auditService;
    private final Clock clock;
    private final long noShowGraceMinutes;

    public AutomationService(AppointmentRepository appointmentRepository, WaitingListService waitingListService,
                             RevokedAccessTokenRepository revokedAccessTokenRepository,
                             RefreshTokenRepository refreshTokenRepository,
                             PasswordResetTokenRepository passwordResetTokenRepository,
                             AuditService auditService, Clock clock,
                             @Value("${app.automation.no-show-grace-minutes:30}") long noShowGraceMinutes) {
        this.appointmentRepository = appointmentRepository;
        this.waitingListService = waitingListService;
        this.revokedAccessTokenRepository = revokedAccessTokenRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.auditService = auditService;
        this.clock = clock;
        this.noShowGraceMinutes = noShowGraceMinutes;
    }

    @Transactional(rollbackFor = Exception.class)
    public AutomationResult runOnce() {
        LocalDateTime now = LocalDateTime.now(clock);

        List<Appointment> missed = appointmentRepository.findMissed(now.minusMinutes(noShowGraceMinutes),
                AppointmentStatus.APPROVED);
        missed.forEach(a -> {
            a.setStatus(AppointmentStatus.NO_SHOW);
            a.setStatusReason("Marked automatically: no consultation was recorded");
        });

        List<Appointment> unanswered = appointmentRepository.findExpiredRequests(now, AppointmentStatus.REQUESTED);
        unanswered.forEach(a -> {
            a.setStatus(AppointmentStatus.CANCELLED);
            a.setStatusReason("Request expired: it was not approved before the appointment time");
        });

        int expiredOffers = waitingListService.expireOffers(now);

        int purged = revokedAccessTokenRepository.deleteExpiredBefore(now)
                + refreshTokenRepository.deleteExpiredBefore(now.minusDays(1))
                + passwordResetTokenRepository.deleteExpiredBefore(now.minusDays(1));

        AutomationResult result = new AutomationResult(now, missed.size(), unanswered.size(), expiredOffers, purged);
        if (missed.size() + unanswered.size() + expiredOffers > 0) {
            auditService.event(AuditAction.AUTOMATION, null, null, null, result.toString());
        }
        return result;
    }
}
