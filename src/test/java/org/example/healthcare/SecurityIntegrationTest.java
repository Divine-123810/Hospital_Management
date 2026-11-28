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
import org.springframework.http.MediaType;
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
class SecurityIntegrationTest extends ApiTestSupport {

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
    void noToken_returns401() throws Exception {
        mockMvc.perform(get("/api/patients"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void invalidToken_returns401_withTheReason() throws Exception {
        mockMvc.perform(get("/api/patients").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("The token is not valid"));
    }

    @Test
    void wrongPassword_returns401() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"Wrong-pass1\"}".formatted(ADMIN_EMAIL)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void signUp_createsAPatient_andReturnsAWorkingToken() throws Exception {
        String body = call(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName":"Sam","lastName":"Smith","email":"Sam@Mail.com","password":"Patient@123",
                 "gender":"MALE","dateOfBirth":"1995-02-03"}"""), status().isCreated());
        String token = com.jayway.jsonpath.JsonPath.read(body, "$.accessToken");
        mockMvc.perform(as(token, get("/api/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PATIENT"))
                .andExpect(jsonPath("$.email").value("sam@mail.com"))
                .andExpect(jsonPath("$.patientId").isNumber());
        mockMvc.perform(as(token, get("/api/patients/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientNumber").isString());
    }

    @Test
    void patient_cannotDoStaffWork() throws Exception {
        String admin = adminToken();
        registerPatient(admin, "John Doe", "john@mail.com", "1199080012345678");
        String patient = login("john@mail.com", "Patient@123");

        mockMvc.perform(as(patient, post("/api/users/staff")).content("""
                {"fullName":"Fake Admin","email":"fake@mail.com","password":"Fake@1234","role":"ADMIN"}"""))
                .andExpect(status().isForbidden());
        mockMvc.perform(as(patient, get("/api/patients"))).andExpect(status().isForbidden());
        mockMvc.perform(as(patient, post("/api/departments")).content("{\"name\":\"Radiology\"}")).andExpect(status().isForbidden());
        mockMvc.perform(as(patient, get("/api/users"))).andExpect(status().isForbidden());
    }

    @Test
    void patientNumberOfSomeoneElse_returns403() throws Exception {
        String admin = adminToken();
        registerPatient(admin, "John Doe", "john@mail.com", "1199080012345678");
        String maryNumber = com.jayway.jsonpath.JsonPath.read(
                registerPatient(admin, "Mary Jane", "mary@mail.com", "1199080012345679"), "$.patientNumber");
        String john = login("john@mail.com", "Patient@123");
        mockMvc.perform(as(john, get("/api/patients/number/{n}", maryNumber))).andExpect(status().isForbidden());
    }

    @Test
    void doctor_cannotSeeAPatientWhoIsNotAssigned() throws Exception {
        String admin = adminToken();
        long department = createDepartment(admin, "Neurology");
        createDoctor(admin, "doc@hospital.local", "MED-0100", department);
        long patientId = id(registerPatient(admin, "John Doe", "john@mail.com", "1199080012345678"), "$.patientId");
        String doctor = login("doc@hospital.local", "Doctor@123");
        mockMvc.perform(as(doctor, get("/api/patients/{id}", patientId))).andExpect(status().isForbidden());
        mockMvc.perform(as(doctor, get("/api/patients"))).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void deactivatedAccount_tokenStopsWorkingImmediately() throws Exception {
        String admin = adminToken();
        long userId = id(createStaff(admin, "desk@hospital.local", "RECEPTIONIST", null), "$.userId");
        String receptionist = login("desk@hospital.local", "Staff@1234");
        mockMvc.perform(as(receptionist, get("/api/patients"))).andExpect(status().isOk());

        mockMvc.perform(as(admin, patch("/api/users/{id}/status", userId)).content("{\"enabled\":false}"))
                .andExpect(status().isOk());
        mockMvc.perform(as(receptionist, get("/api/patients")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("This account is deactivated"));
    }

    @Test
    void admin_cannotDeactivateHimself_orChangeADoctorsRole() throws Exception {
        String admin = adminToken();
        long adminId = id(call(as(admin, get("/api/auth/me")), status().isOk()), "$.userId");
        mockMvc.perform(as(admin, patch("/api/users/{id}/status", adminId)).content("{\"enabled\":false}"))
                .andExpect(status().isUnprocessableEntity());

        long department = createDepartment(admin, "Surgery");
        createDoctor(admin, "doc@hospital.local", "MED-0200", department);
        String doctor = login("doc@hospital.local", "Doctor@123");
        long doctorUserId = id(call(as(doctor, get("/api/auth/me")), status().isOk()), "$.userId");
        mockMvc.perform(as(admin, patch("/api/users/{id}/role", doctorUserId)).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void usersCanBeListedByRole() throws Exception {
        String admin = adminToken();
        createStaff(admin, "desk1@hospital.local", "RECEPTIONIST", null);
        createStaff(admin, "desk2@hospital.local", "RECEPTIONIST", null);
        mockMvc.perform(as(admin, get("/api/users").param("role", "RECEPTIONIST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void validationErrors_return400_withFieldMessages() throws Exception {
        String admin = adminToken();
        mockMvc.perform(as(admin, post("/api/patients")).content("""
                {"fullName":"J","email":"not-an-email","nationalId":"123"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.fullName").exists())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.nationalId").exists())
                .andExpect(jsonPath("$.validationErrors.gender").exists());
    }
}
