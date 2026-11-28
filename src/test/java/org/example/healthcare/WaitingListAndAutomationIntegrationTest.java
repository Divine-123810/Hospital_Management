package org.example.healthcare;

import org.example.healthcare.support.ApiTestSupport;
import org.example.healthcare.support.TestClockConfig.MutableClock;
import org.example.healthcare.support.TestClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
@Transactional
class WaitingListAndAutomationIntegrationTest extends ApiTestSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MutableClock clock;

    @Override
    protected MockMvc mvc() {
        return mockMvc;
    }

    @BeforeEach
    void resetClock() {
        clock.set(TestClockConfig.MONDAY_7AM);
    }

    @Test
    void cancelledSlot_isOfferedToTheWaitingPatient_whoBooksIt() throws Exception {
        String admin = adminToken();
        long doctorId = createDoctor(admin, "alice@hospital.local", "MED-1000", createDepartment(admin, "ENT"));
        setMondayMorningAvailability(admin, doctorId);
        long first = id(registerPatient(admin, "First Patient", "first@mail.com", "3000000000000001"), "$.patientId");
        registerPatient(admin, "Second Patient", "second@mail.com", "3000000000000002");
        String second = login("second@mail.com", "Patient@123");

        long appointmentId = id(call(as(admin, post("/api/appointments")).content("""
                {"patientId":%d,"doctorId":%d,"startTime":"2031-01-06T10:00:00"}""".formatted(first, doctorId)),
                status().isCreated()), "$.appointmentId");

        long entryId = id(call(as(second, post("/api/waiting-list")).content("""
                {"doctorId":%d,"preferredDate":"2031-01-06"}""".formatted(doctorId)), status().isCreated()), "$.entryId");

        mockMvc.perform(as(admin, patch("/api/appointments/{id}/cancel", appointmentId)).content("{\"reason\":\"Travel\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(as(second, get("/api/waiting-list")))
                .andExpect(jsonPath("$.content[0].status").value("OFFERED"))
                .andExpect(jsonPath("$.content[0].offeredStartTime").value(org.hamcrest.Matchers.startsWith("2031-01-06T10:00")));

        mockMvc.perform(as(second, post("/api/waiting-list/{id}/accept", entryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.appointmentId").isNumber());

        mockMvc.perform(as(admin, get("/api/appointments/reminders").param("withinHours", "24")))
                .andExpect(jsonPath("$[0].patientEmail").value("second@mail.com"));
    }

    @Test
    void automation_marksNoShows_andExpiresUnansweredRequests_andReportsCountThem() throws Exception {
        String admin = adminToken();
        long doctorId = createDoctor(admin, "bob@hospital.local", "MED-1001", createDepartment(admin, "Orthopedics"));
        setMondayMorningAvailability(admin, doctorId);
        long patientId = id(registerPatient(admin, "Busy Patient", "busy@mail.com", "3000000000000003"), "$.patientId");
        String patient = login("busy@mail.com", "Patient@123");

        call(as(admin, post("/api/appointments")).content("""
                {"patientId":%d,"doctorId":%d,"startTime":"2031-01-06T08:30:00"}""".formatted(patientId, doctorId)),
                status().isCreated());
        call(as(patient, post("/api/appointments/request")).content("""
                {"doctorId":%d,"startTime":"2031-01-06T11:00:00","reason":"Knee pain"}""".formatted(doctorId)),
                status().isCreated());

        clock.set(TestClockConfig.MONDAY_7AM.withHour(12));
        mockMvc.perform(as(admin, post("/api/automation/run")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.markedNoShow").value(1))
                .andExpect(jsonPath("$.expiredRequests").value(1));

        mockMvc.perform(as(admin, get("/api/reports/summary").param("from", "2031-01-06").param("to", "2031-01-06")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.appointments").value(2))
                .andExpect(jsonPath("$.appointmentsByStatus.NO_SHOW").value(1))
                .andExpect(jsonPath("$.appointmentsByStatus.CANCELLED").value(1))
                .andExpect(jsonPath("$.noShowRatePercent").value(100.0));

        String doctor = login("bob@hospital.local", "Doctor@123");
        mockMvc.perform(as(doctor, get("/api/reports/doctors/me").param("from", "2031-01-06").param("to", "2031-01-06")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distinctPatients").value(1));
        mockMvc.perform(as(admin, get("/api/reports/appointments-per-day").param("from", "2031-01-05").param("to", "2031-01-07")))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[1].noShow").value(1));
    }

    @Test
    void reportPeriodLongerThanAYear_isRefused() throws Exception {
        mockMvc.perform(as(adminToken(), get("/api/reports/summary").param("from", "2030-01-01").param("to", "2031-06-01")))
                .andExpect(status().isBadRequest());
    }
}
