package com.example.fp.controller;

import com.example.fp.dto.LoginRequest;
import com.example.fp.dto.LoginResponse;
import com.example.fp.dto.RegisterRequest;
import com.example.fp.exception.EmailAlreadyRegisteredException;
import com.example.fp.exception.InvalidCredentialsException;
import com.example.fp.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @Test
    void successfulRegistrationReturnsCreatedAndPassesNormalizedEmail() throws Exception {
        when(userService.registerUser(any(RegisterRequest.class))).thenReturn("User registered successfully");

        mockMvc.perform(post("/api/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("  Traveler@Example.COM  ", "secure-pass-123")))
                .andExpect(status().isCreated());

        var captor = org.mockito.ArgumentCaptor.forClass(RegisterRequest.class);
        verify(userService).registerUser(captor.capture());
        org.junit.jupiter.api.Assertions.assertEquals("traveler@example.com", captor.getValue().getEmail());
    }

    @Test
    void duplicateEmailReturnsConflictProblemDetail() throws Exception {
        when(userService.registerUser(any(RegisterRequest.class)))
                .thenThrow(new EmailAlreadyRegisteredException());

        mockMvc.perform(post("/api/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("traveler@example.com", "secure-pass-123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("urn:travellore:problems:duplicate-email"))
                .andExpect(jsonPath("$.title").value("Email already registered"));
    }

    @Test
    void invalidLoginReturnsUnauthorizedProblemDetail() throws Exception {
        when(userService.login(any(LoginRequest.class))).thenThrow(new InvalidCredentialsException());

        mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("traveler@example.com", "wrong-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("urn:travellore:problems:invalid-credentials"))
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    @Test
    void invalidEmailReturnsFieldValidationProblemDetail() throws Exception {
        mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("not-an-email", "secure-pass-123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:travellore:problems:validation"))
                .andExpect(jsonPath("$.errors.email[0]").exists());

        verify(userService, never()).login(any(LoginRequest.class));
    }

    @Test
    void validationProblemContainsErrorsForEveryInvalidField() throws Exception {
        mockMvc.perform(post("/api/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userName", " ", "email", "bad", "password", " "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.userName[0]").exists())
                .andExpect(jsonPath("$.errors.email[0]").exists())
                .andExpect(jsonPath("$.errors.password[0]").exists());
    }

    @Test
    void whitespacePaddedLoginEmailReachesServiceNormalized() throws Exception {
        when(userService.login(any(LoginRequest.class)))
                .thenReturn(new LoginResponse("Login successful", null));

        mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("  Traveler@Example.COM  ", "secure-pass-123")))
                .andExpect(status().isOk());

        var captor = org.mockito.ArgumentCaptor.forClass(LoginRequest.class);
        verify(userService).login(captor.capture());
        org.junit.jupiter.api.Assertions.assertEquals("traveler@example.com", captor.getValue().getEmail());
    }

    @Test
    void passwordAt72Utf8BytesIsAccepted() throws Exception {
        when(userService.registerUser(any(RegisterRequest.class))).thenReturn("User registered successfully");

        mockMvc.perform(post("/api/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("traveler@example.com", "é".repeat(36))))
                .andExpect(status().isCreated());

        verify(userService).registerUser(any(RegisterRequest.class));
    }

    @Test
    void passwordOver72Utf8BytesIsRejectedForRegistrationAndLogin() throws Exception {
        String password = "é".repeat(37); // 74 UTF-8 bytes, but only 37 Java characters.

        mockMvc.perform(post("/api/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("traveler@example.com", password)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password[0]").value("Password must not exceed 72 UTF-8 bytes"));

        mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("traveler@example.com", password)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password[0]").value("Password must not exceed 72 UTF-8 bytes"));

        verify(userService, never()).registerUser(any(RegisterRequest.class));
        verify(userService, never()).login(any(LoginRequest.class));
    }

    @Test
    void malformedJsonReturnsSafeBadRequestProblemDetail() throws Exception {
        mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:travellore:problems:malformed-request"))
                .andExpect(jsonPath("$.title").value("Malformed request"))
                .andExpect(jsonPath("$.detail").value("Request body is invalid"));
    }

    private String registerJson(String email, String password) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "userName", "Traveler", "email", email, "password", password));
    }

    private String loginJson(String email, String password) throws Exception {
        return objectMapper.writeValueAsString(Map.of("email", email, "password", password));
    }
}
