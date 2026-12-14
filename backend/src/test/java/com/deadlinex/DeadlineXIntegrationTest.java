package com.deadlinex;

import com.deadlinex.dto.LoginRequest;
import com.deadlinex.dto.RegisterRequest;
import com.deadlinex.dto.TaskRequest;
import com.deadlinex.model.enums.TaskCategory;
import com.deadlinex.model.enums.TaskDifficulty;
import com.deadlinex.model.enums.TaskStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DeadlineXIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void fullAuthTaskPlannerNotificationAnalyticsFlow() throws Exception {
        // 1. Unauthenticated access to protected route is rejected
        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isForbidden());

        // 2. Register Student A
        RegisterRequest regA = new RegisterRequest(
                "Aarav Sharma", "aarav@university.edu", "SecurePass123", "SecurePass123", "IIT Delhi");
        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("aarav@university.edu"))
                .andReturn();

        String tokenA = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("token").asText();

        // 3. Login Student A
        LoginRequest loginA = new LoginRequest("aarav@university.edu", "SecurePass123");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());

        // 4. Create Task for Student A (due in 12 hours -> CRITICAL)
        TaskRequest taskReq = new TaskRequest(
                "Operating Systems Lab 4",
                "Implement paging simulation in C",
                "Operating Systems",
                TaskCategory.LAB_WORK,
                LocalDateTime.now().plusHours(12),
                120,
                TaskDifficulty.HARD,
                TaskStatus.PENDING
        );

        MvcResult taskRes = mockMvc.perform(post("/api/tasks")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(taskReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priorityLevel").value("CRITICAL"))
                .andReturn();

        long taskId = objectMapper.readTree(taskRes.getResponse().getContentAsString()).get("id").asLong();

        // 5. Generate Study Plan
        mockMvc.perform(post("/api/planner/generate")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"days\": 3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduledSessions").isArray());

        // 6. Notifications generated for < 24h task
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("REMINDER_1_DAY"));

        // 7. Register Student B and verify Student B cannot access Student A's task
        RegisterRequest regB = new RegisterRequest(
                "Priya Nair", "priya@university.edu", "PassWord999", "PassWord999", "NIT Trichy");
        MvcResult regBRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regB)))
                .andExpect(status().isCreated())
                .andReturn();
        String tokenB = objectMapper.readTree(regBRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/tasks/" + taskId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // 8. Complete task and verify Dashboard & Analytics
        mockMvc.perform(patch("/api/tasks/" + taskId + "/complete")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(get("/api/analytics")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(1))
                .andExpect(jsonPath("$.completedTasks").value(1))
                .andExpect(jsonPath("$.completionPercentage").value(100.0));

        // 9. Verify HttpOnly cookies, pagination, refresh rotation, and logout revocation
        MvcResult cookieLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginA)))
                .andExpect(status().isOk())
                .andExpect(cookie().httpOnly("dx_access_token", true))
                .andExpect(cookie().httpOnly("dx_refresh_token", true))
                .andReturn();

        Cookie accessCookie = cookieLogin.getResponse().getCookie("dx_access_token");
        Cookie refreshCookie = cookieLogin.getResponse().getCookie("dx_refresh_token");
        assert accessCookie != null && refreshCookie != null;

        mockMvc.perform(get("/api/tasks/paged?page=0&size=5").cookie(accessCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        MvcResult refreshed = mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(cookie().httpOnly("dx_access_token", true))
                .andReturn();

        Cookie newRefreshCookie = refreshed.getResponse().getCookie("dx_refresh_token");
        assert newRefreshCookie != null;

        mockMvc.perform(post("/api/auth/logout").cookie(newRefreshCookie))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/refresh").cookie(newRefreshCookie))
                .andExpect(status().isUnauthorized());
    }
}
