package org.example.healthcare;

import com.jayway.jsonpath.JsonPath;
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

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
@Transactional
class SecurityHardeningIntegrationTest extends ApiTestSupport {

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

    private String loginBody(String email, String password) throws Exception {
        return call(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)), status().isOk());
    }

    private String refresh(String refreshToken) {
        return "{\"refreshToken\":\"%s\"}".formatted(refreshToken);
    }

    @Test
    void refreshTokens_rotate_andReuseEndsEverySession() throws Exception {
        String admin = adminToken();
        createStaff(admin, "desk@hospital.local", "RECEPTIONIST", null);
        String first = loginBody("desk@hospital.local", "Staff@1234");
        String oldRefresh = JsonPath.read(first, "$.refreshToken");

        String second = call(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(refresh(oldRefresh)),
                status().isOk());
        String newAccess = JsonPath.read(second, "$.accessToken");
        String newRefresh = JsonPath.read(second, "$.refreshToken");
        mockMvc.perform(as(newAccess, get("/api/auth/me"))).andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(refresh(oldRefresh)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(refresh(newRefresh)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(as(newAccess, get("/api/auth/me"))).andExpect(status().isUnauthorized());
    }

    @Test
    void logout_revokesTheAccessTokenAtOnce() throws Exception {
        String admin = adminToken();
        createStaff(admin, "desk@hospital.local", "RECEPTIONIST", null);
        String body = loginBody("desk@hospital.local", "Staff@1234");
        String access = JsonPath.read(body, "$.accessToken");
        String refreshToken = JsonPath.read(body, "$.refreshToken");

        mockMvc.perform(as(access, post("/api/auth/logout")).content(refresh(refreshToken)))
                .andExpect(status().isNoContent());
        mockMvc.perform(as(access, get("/api/auth/me")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("This token was logged out, please log in again"));
        mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(refresh(refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fiveWrongPasswords_lockTheAccount_untilAnAdminUnlocksIt() throws Exception {
        String admin = adminToken();
        long userId = id(createStaff(admin, "nurse@hospital.local", "NURSE", createDepartment(admin, "Oncology")), "$.userId");
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"nurse@hospital.local\",\"password\":\"Wrong-pass1\"}"))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nurse@hospital.local\",\"password\":\"Staff@1234\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("locked")));

        mockMvc.perform(as(admin, patch("/api/users/{id}/unlock", userId))).andExpect(status().isOk());
        loginBody("nurse@hospital.local", "Staff@1234");
    }

    @Test
    void passwordReset_setsANewPassword_andEndsOldSessions() throws Exception {
        String admin = adminToken();
        createStaff(admin, "desk@hospital.local", "RECEPTIONIST", null);
        String oldAccess = login("desk@hospital.local", "Staff@1234");

        String requested = call(post("/api/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"desk@hospital.local\"}"), status().isAccepted());
        String token = JsonPath.read(requested, "$.resetToken");

        mockMvc.perform(post("/api/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\",\"newPassword\":\"Brand-new1\"}".formatted(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"%s\",\"newPassword\":\"Another-1\"}".formatted(token)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(as(oldAccess, get("/api/auth/me"))).andExpect(status().isUnauthorized());
        login("desk@hospital.local", "Brand-new1");
    }

    @Test
    void unknownEmail_getsTheSameResetAnswer() throws Exception {
        mockMvc.perform(post("/api/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@nowhere.com\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.resetToken").doesNotExist());
    }

    @Test
    void changingThePassword_endsTheOtherSessions() throws Exception {
        String admin = adminToken();
        createStaff(admin, "desk@hospital.local", "RECEPTIONIST", null);
        String laptop = login("desk@hospital.local", "Staff@1234");
        String phone = login("desk@hospital.local", "Staff@1234");

        String changed = call(as(laptop, post("/api/auth/change-password"))
                .content("{\"currentPassword\":\"Staff@1234\",\"newPassword\":\"Changed-123\"}"), status().isOk());
        String laptopAgain = JsonPath.read(changed, "$.accessToken");

        mockMvc.perform(as(phone, get("/api/auth/me"))).andExpect(status().isUnauthorized());
        mockMvc.perform(as(laptopAgain, get("/api/auth/me"))).andExpect(status().isOk());
    }

    @Test
    void refusedAccess_isInThePatientsAccessLog() throws Exception {
        String admin = adminToken();
        long department = createDepartment(admin, "Dermatology");
        createDoctor(admin, "derm@hospital.local", "MED-0300", department);
        long patientId = id(registerPatient(admin, "John Doe", "john@mail.com", "1199080012345678"), "$.patientId");
        String doctor = login("derm@hospital.local", "Doctor@123");

        mockMvc.perform(as(doctor, get("/api/patients/{id}", patientId))).andExpect(status().isForbidden());

        mockMvc.perform(as(admin, get("/api/patients/{id}/access-log", patientId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].action", hasItem("ACCESS_DENIED")))
                .andExpect(jsonPath("$.content[*].userEmail", hasItem("derm@hospital.local")));
    }
}
