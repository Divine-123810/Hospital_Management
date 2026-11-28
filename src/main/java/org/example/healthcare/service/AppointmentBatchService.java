package org.example.healthcare.service;

import lombok.RequiredArgsConstructor;
import org.example.healthcare.dto.request.AppointmentRequest;
import org.example.healthcare.dto.request.BatchBookingRequest;
import org.example.healthcare.dto.response.AppointmentResponse;
import org.example.healthcare.dto.response.BatchBookingResponse;
import org.example.healthcare.exception.GlobalExceptionHandler.AppointmentConflictException;
import org.example.healthcare.exception.GlobalExceptionHandler.BusinessRuleException;
import org.example.healthcare.exception.GlobalExceptionHandler.ResourceNotFoundException;
import org.example.healthcare.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AppointmentBatchService {

    private final AppointmentService appointmentService;

    @Transactional(rollbackFor = Exception.class)
    public BatchBookingResponse bookAll(BatchBookingRequest request, AuthenticatedUser actor) {
        List<AppointmentRequest> entries = request.getAppointments();
        List<BatchBookingResponse.Item> results = new ArrayList<>();
        int booked = 0;
        for (int i = 0; i < entries.size(); i++) {
            try {
                AppointmentResponse saved = appointmentService.scheduleWithSavepoint(entries.get(i), actor);
                results.add(new BatchBookingResponse.Item(i, true, saved, null));
                booked++;
            } catch (ResourceNotFoundException | AppointmentConflictException | BusinessRuleException ex) {
                results.add(new BatchBookingResponse.Item(i, false, null, ex.getMessage()));
            }
        }
        return new BatchBookingResponse(entries.size(), booked, entries.size() - booked, results);
    }
}
