package com.exelynt.booking;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
class ResourceBookingApplicationTests {

    @Autowired
    private MockMvc mockMvc;


    // =====================================================
    // 1. APPLICATION CONTEXT
    // =====================================================

    @Test
    void contextLoads() {
    }


    // =====================================================
    // 2. LOGIN - ADMIN
    // =====================================================

    @Test
    void adminLoginShouldReturnToken() throws Exception {

        String requestBody = """
                {
                    "username": "admin",
                    "password": "admin123"
                }
                """;

        mockMvc.perform(
                post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").exists())
        .andExpect(jsonPath("$.username").value("admin"))
        .andExpect(jsonPath("$.role").value("ADMIN"));
    }


    // =====================================================
    // 3. LOGIN - USER
    // =====================================================

    @Test
    void userLoginShouldReturnToken() throws Exception {

        String requestBody = """
                {
                    "username": "user",
                    "password": "user123"
                }
                """;

        mockMvc.perform(
                post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").exists())
        .andExpect(jsonPath("$.username").value("user"))
        .andExpect(jsonPath("$.role").value("USER"));
    }


    // =====================================================
    // 4. UNAUTHENTICATED USER -> 401
    // =====================================================

    @Test
    void unauthenticatedUserShouldGet401() throws Exception {

        mockMvc.perform(
                get("/resources/1")
        )
        .andExpect(status().isUnauthorized());
    }


    // =====================================================
    // 5. USER CAN VIEW RESOURCE
    // =====================================================

    @Test
    void userShouldBeAbleToViewResource() throws Exception {

        String token = loginAndGetToken(
                "user",
                "user123"
        );

        mockMvc.perform(
                get("/resources/1")
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
        )
        .andExpect(status().isOk());
    }


    // =====================================================
    // 6. ADMIN CAN VIEW RESOURCE
    // =====================================================

    @Test
    void adminShouldBeAbleToViewResource() throws Exception {

        String token = loginAndGetToken(
                "admin",
                "admin123"
        );

        mockMvc.perform(
                get("/resources/1")
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
        )
        .andExpect(status().isOk());
    }


    // =====================================================
    // 7. USER CANNOT CREATE RESOURCE
    // =====================================================

    @Test
    void userShouldNotBeAbleToCreateResource() throws Exception {

        String token = loginAndGetToken(
                "user",
                "user123"
        );

        String requestBody = """
                {
                    "name": "User Restricted Resource",
                    "description": "Test resource",
                    "price": 1000,
                    "available": true
                }
                """;

        mockMvc.perform(
                post("/resources")
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody)
        )
        .andExpect(status().isForbidden());
    }


    // =====================================================
    // 8. ADMIN CAN CREATE RESOURCE
    // =====================================================

    @Test
    void adminShouldBeAbleToCreateResource() throws Exception {

        String token = loginAndGetToken(
                "admin",
                "admin123"
        );

        String requestBody = """
                {
                    "name": "Test Resource",
                    "description": "Created during automated test",
                    "price": 1200,
                    "available": true
                }
                """;

        mockMvc.perform(
                post("/resources")
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody)
        )
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.name").value("Test Resource"))
        .andExpect(jsonPath("$.price").value(1200));
    }


    // =====================================================
    // 9. USER CAN VIEW RESERVATIONS
    // =====================================================

    @Test
    void userShouldBeAbleToViewReservations() throws Exception {

        String token = loginAndGetToken(
                "user",
                "user123"
        );

        mockMvc.perform(
                get("/reservations")
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
        )
        .andExpect(status().isOk());
    }


    // =====================================================
    // 10. ADMIN CAN VIEW ALL RESERVATIONS
    // =====================================================

    @Test
    void adminShouldBeAbleToViewAllReservations() throws Exception {

        String token = loginAndGetToken(
                "admin",
                "admin123"
        );

        mockMvc.perform(
                get("/reservations")
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
        )
        .andExpect(status().isOk());
    }


    // =====================================================
    // 11. RESERVATION FILTERING
    // =====================================================

    @Test
    void reservationFilteringShouldWork() throws Exception {

        String token = loginAndGetToken(
                "admin",
                "admin123"
        );

        mockMvc.perform(
                get("/reservations")
                        .param("status", "PENDING")
                        .param("minPrice", "1000")
                        .param("maxPrice", "2000")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sortBy", "id")
                        .param("direction", "asc")
                        .header(
                                "Authorization",
                                "Bearer " + token
                        )
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").exists())
        .andExpect(jsonPath("$.size").value(10))
        .andExpect(jsonPath("$.number").value(0));
    }


    // =====================================================
    // HELPER METHOD
    // =====================================================

    private String loginAndGetToken(
            String username,
            String password) throws Exception {

        String requestBody = """
                {
                    "username": "%s",
                    "password": "%s"
                }
                """.formatted(username, password);

        String response = mockMvc.perform(
                post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody)
        )
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();

        return extractToken(response);
    }


    private String extractToken(String response) {

        String marker = "\"token\":\"";

        int start = response.indexOf(marker);

        if (start == -1) {
            throw new RuntimeException(
                    "Token not found in login response"
            );
        }

        start += marker.length();

        int end = response.indexOf(
                "\"",
                start
        );

        return response.substring(
                start,
                end
        );
    }
}