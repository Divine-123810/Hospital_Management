package org.example.healthcare.support;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public abstract class ApiTestSupport {

    public static final String ADMIN_EMAIL = "admin@hospital.local";
    public static final String ADMIN_PASSWORD = "Admin@12345";

    protected abstract MockMvc mvc();

    protected String login(String email, String password) throws Exception {
        String body = mvc().perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    protected String adminToken() throws Exception {
        return login(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    protected static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    protected String call(MockHttpServletRequestBuilder request, ResultMatcher expectedStatus) throws Exception {
        MvcResult result = mvc().perform(request).andExpect(expectedStatus).andReturn();
        return result.getResponse().getContentAsString();
    }

    protected static long id(String json, String path) {
        Number value = JsonPath.read(json, path);
        return value.longValue();
    }

    protected long createDepartment(String admin, String name) throws Exception {
        return id(call(as(admin, post("/api/departments")).content("{\"name\":\"%s\"}".formatted(name)),
                status().isCreated()), "$.departmentId");
    }

    protected long createDoctor(String admin, String email, String license, long departmentId) throws Exception {
        String json = """
                {"firstName":"Alice","lastName":"Mukamana","email":"%s","password":"Doctor@123",
                 "phone":"+250788123456","sex":"FEMALE","specialization":"Cardiology","clinic":"Heart Clinic",
                 "licenseNumber":"%s","departmentId":%d}""".formatted(email, license, departmentId);
        return id(call(as(admin, post("/api/doctors")).content(json), status().isCreated()), "$.doctorId");
    }

    protected void setMondayMorningAvailability(String token, long doctorId) throws Exception {
        call(as(token, org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/doctors/{id}/availability", doctorId))
                        .content("{\"slots\":[{\"dayOfWeek\":\"MONDAY\",\"startTime\":\"08:00\",\"endTime\":\"12:00\"}]}"),
                status().isOk());
    }

    protected String createStaff(String admin, String email, String role, Long departmentId) throws Exception {
        String department = departmentId == null ? "" : ",\"departmentId\":" + departmentId;
        String json = """
                {"fullName":"Staff Member","email":"%s","password":"Staff@1234","role":"%s"%s}"""
                .formatted(email, role, department);
        return call(as(admin, post("/api/users/staff")).content(json), status().isCreated());
    }

    protected String registerPatient(String staff, String name, String email, String nationalId) throws Exception {
        String json = """
                {"fullName":"%s","gender":"MALE","dateOfBirth":"1990-05-17","email":"%s","phone":"+250788000222",
                 "nationalId":"%s","password":"Patient@123"}""".formatted(name, email, nationalId);
        return call(as(staff, post("/api/patients")).content(json), status().isCreated());
    }
}
