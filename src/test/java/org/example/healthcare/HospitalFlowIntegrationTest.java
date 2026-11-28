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

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
@Transactional
class HospitalFlowIntegrationTest extends ApiTestSupport {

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
    void fullHospitalFlow() throws Exception {
        String admin = adminToken();

        long cardiology = createDepartment(admin, "Cardiology");
        long doctorId = createDoctor(admin, "alice@hospital.local", "MED-0001", cardiology);
        String doctor = login("alice@hospital.local", "Doctor@123");
        setMondayMorningAvailability(doctor, doctorId);
        createStaff(admin, "desk@hospital.local", "RECEPTIONIST", null);
        createStaff(admin, "nurse@hospital.local", "NURSE", cardiology);
        String receptionist = login("desk@hospital.local", "Staff@1234");
        String nurse = login("nurse@hospital.local", "Staff@1234");

        String johnJson = registerPatient(receptionist, "John Doe", "john@mail.com", "1199080012345678");
        long johnId = id(johnJson, "$.patientId");
        String johnNumber = com.jayway.jsonpath.JsonPath.read(johnJson, "$.patientNumber");
        assertThat(johnNumber).matches("PAT-2031-\\d{6}");
        long maryId = id(registerPatient(receptionist, "Mary Jane", "mary@mail.com", "1199080012345679"), "$.patientId");
        String john = login("john@mail.com", "Patient@123");

        call(as(receptionist, get("/api/patients/number/{n}", johnNumber)), status().isOk());

        String requested = call(as(john, post("/api/appointments/request")).content("""
                {"doctorId":%d,"startTime":"2031-01-06T10:00:00","reason":"Chest pain"}""".formatted(doctorId)),
                status().isCreated());
        long appointmentId = id(requested, "$.appointmentId");
        assertThat((String) com.jayway.jsonpath.JsonPath.read(requested, "$.status")).isEqualTo("REQUESTED");
        mockMvc.perform(as(doctor, patch("/api/appointments/{id}/approve", appointmentId)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));

        String slot = """
                {"patientId":%d,"doctorId":%d,"startTime":"%s","reason":"Check-up"}""";
        mockMvc.perform(as(receptionist, post("/api/appointments"))
                        .content(slot.formatted(maryId, doctorId, "2031-01-06T10:00:00")))
                .andExpect(status().isConflict());
        mockMvc.perform(as(receptionist, post("/api/appointments"))
                        .content(slot.formatted(maryId, doctorId, "2031-01-06T14:00:00")))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(as(john, get("/api/patients/{id}", maryId))).andExpect(status().isForbidden());
        mockMvc.perform(as(john, get("/api/patients/{id}/medical-history", maryId))).andExpect(status().isForbidden());
        mockMvc.perform(as(receptionist, get("/api/patients/{id}/medical-history", johnId))).andExpect(status().isForbidden());

        clock.advance(Duration.ofMinutes(210));
        String consultation = call(as(doctor, post("/api/consultations")).content("""
                {"appointmentId":%d,"chiefComplaint":"Headache and dizziness","clinicalNotes":"BP 160/100",
                 "privateNotes":"Consider secondary causes",
                 "diagnoses":[{"code":"I10","description":"Essential hypertension","severity":"MODERATE"}],
                 "prescriptions":[{"medicationName":"Amlodipine","dosage":"5 mg","frequency":"Once daily",
                                   "durationDays":30}]}""".formatted(appointmentId)), status().isCreated());
        long consultationId = id(consultation, "$.consultationId");
        mockMvc.perform(as(doctor, get("/api/appointments/{id}", appointmentId)))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(as(john, get("/api/patients/{id}/medical-history", johnId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].diagnoses[0].code").value("I10"))
                .andExpect(jsonPath("$.content[0].prescriptions[0].medicationName").value("Amlodipine"))
                .andExpect(jsonPath("$.content[0].privateNotes").doesNotExist());
        mockMvc.perform(as(doctor, get("/api/consultations/{id}", consultationId)))
                .andExpect(jsonPath("$.privateNotes").value("Consider secondary causes"));

        mockMvc.perform(as(admin, post("/api/consultations/{id}/diagnoses", consultationId))
                        .content("{\"description\":\"Something\"}"))
                .andExpect(status().isForbidden());

        String observation = call(as(nurse, post("/api/patients/{id}/observations", johnId))
                .content("{\"type\":\"BLOOD_PRESSURE\",\"value\":\"150/95\",\"unit\":\"mmHg\"}"), status().isCreated());
        long observationId = id(observation, "$.observationId");
        mockMvc.perform(as(nurse, put("/api/observations/{id}", observationId))
                        .content("{\"type\":\"BLOOD_PRESSURE\",\"value\":\"140/90\",\"unit\":\"mmHg\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supersedesId").value(observationId));
        mockMvc.perform(as(john, get("/api/patients/{id}/observations", johnId)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].value").value("140/90"));
        mockMvc.perform(as(john, get("/api/patients/{id}/observations", johnId).param("includeSuperseded", "true")))
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(as(nurse, get("/api/patients/{id}", johnId))).andExpect(status().isOk());
        mockMvc.perform(as(nurse, get("/api/patients/{id}", maryId))).andExpect(status().isForbidden());

        mockMvc.perform(as(doctor, get("/api/patients")))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].patientId").value(johnId));
    }

    @Test
    void batchBooking_savesTheGoodEntries_andReportsTheRefusedOnes() throws Exception {
        String admin = adminToken();
        long department = createDepartment(admin, "General Medicine");
        long doctorId = createDoctor(admin, "bob@hospital.local", "MED-0002", department);
        setMondayMorningAvailability(admin, doctorId);
        long p1 = id(registerPatient(admin, "Patient One", "one@mail.com", "1000000000000001"), "$.patientId");
        long p2 = id(registerPatient(admin, "Patient Two", "two@mail.com", "1000000000000002"), "$.patientId");

        String batch = """
                {"appointments":[
                  {"patientId":%1$d,"doctorId":%3$d,"startTime":"2031-01-06T09:00:00"},
                  {"patientId":%2$d,"doctorId":%3$d,"startTime":"2031-01-06T09:00:00"},
                  {"patientId":%2$d,"doctorId":%3$d,"startTime":"2031-01-06T09:30:00"},
                  {"patientId":999999,"doctorId":%3$d,"startTime":"2031-01-06T11:00:00"}
                ]}""".formatted(p1, p2, doctorId);
        mockMvc.perform(as(admin, post("/api/appointments/batch")).content(batch))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.booked").value(2))
                .andExpect(jsonPath("$.failed").value(2))
                .andExpect(jsonPath("$.results[1].booked").value(false))
                .andExpect(jsonPath("$.results[3].booked").value(false));
    }

    @Test
    void patientReschedule_needsApprovalAgain_andCancelWorks() throws Exception {
        String admin = adminToken();
        long department = createDepartment(admin, "Pediatrics");
        long doctorId = createDoctor(admin, "carol@hospital.local", "MED-0003", department);
        setMondayMorningAvailability(admin, doctorId);
        long patientId = id(registerPatient(admin, "Kid Patient", "kid@mail.com", "2000000000000001"), "$.patientId");
        String patient = login("kid@mail.com", "Patient@123");

        long appointmentId = id(call(as(admin, post("/api/appointments")).content("""
                {"patientId":%d,"doctorId":%d,"startTime":"2031-01-06T08:30:00"}""".formatted(patientId, doctorId)),
                status().isCreated()), "$.appointmentId");

        mockMvc.perform(as(patient, patch("/api/appointments/{id}/reschedule", appointmentId))
                        .content("{\"startTime\":\"2031-01-06T11:30:00\",\"reason\":\"School exam\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REQUESTED"));
        mockMvc.perform(as(patient, patch("/api/appointments/{id}/cancel", appointmentId))
                        .content("{\"reason\":\"Feeling better\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(as(admin, patch("/api/appointments/{id}/approve", appointmentId)))
                .andExpect(status().isUnprocessableEntity());
    }
}
