package com.example.fp.serviceImpl;

import com.example.fp.dto.LoginRequest;
import com.example.fp.dto.LoginResponse;
import com.example.fp.dto.RegisterRequest;
import com.example.fp.entity.User;
import com.example.fp.enums.Role;
import com.example.fp.exception.EmailAlreadyRegisteredException;
import com.example.fp.exception.InvalidCredentialsException;
import com.example.fp.repository.UserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class UserServiceImplTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        userService = new UserServiceImpl(userRepository, passwordEncoder);
    }

    @Test
    void registrationPersistsNormalizedEmailUserRoleAndBCryptHash() {
        RegisterRequest request = registration("  Traveler@Example.COM ", "secure-pass-123");
        when(userRepository.existsByEmail("traveler@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals("User registered successfully", userService.registerUser(request));

        var captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User saved = captor.getValue();
        assertEquals("traveler@example.com", saved.getEmail());
        assertEquals(Role.USER, saved.getRole());
        assertNotEquals(request.getPassword(), saved.getPassword());
        assertTrue(passwordEncoder.matches(request.getPassword(), saved.getPassword()));
    }

    @Test
    void duplicateEmailIsRejected() {
        when(userRepository.existsByEmail("traveler@example.com")).thenReturn(true);

        assertThrows(EmailAlreadyRegisteredException.class,
                () -> userService.registerUser(registration("Traveler@Example.com", "secure-pass-123")));
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void concurrentEmailUniqueViolationIsTranslatedToDuplicateEmailError() {
        when(userRepository.existsByEmail("traveler@example.com")).thenReturn(false);
        ConstraintViolationException databaseViolation = new ConstraintViolationException(
                "duplicate email", new SQLException("unique violation"), "uk_users_email");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("constraint violation", databaseViolation));

        assertThrows(EmailAlreadyRegisteredException.class,
                () -> userService.registerUser(registration("Traveler@Example.com", "secure-pass-123")));
    }

    @Test
    void legacyEmailUniqueViolationIsTranslatedToDuplicateEmailError() {
        when(userRepository.existsByEmail("traveler@example.com")).thenReturn(false);
        ConstraintViolationException databaseViolation = new ConstraintViolationException(
                "duplicate email", new SQLException("unique violation"), "uk6dotkott2kjsp8vw4d0m25fb7");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("constraint violation", databaseViolation));

        assertThrows(EmailAlreadyRegisteredException.class,
                () -> userService.registerUser(registration("Traveler@Example.com", "secure-pass-123")));
    }

    @Test
    void unrelatedUniqueViolationIsNotReportedAsDuplicateEmail() {
        when(userRepository.existsByEmail("traveler@example.com")).thenReturn(false);
        ConstraintViolationException databaseViolation = new ConstraintViolationException(
                "other unique violation", new SQLException("unique violation"), "uk_users_other_field");
        DataIntegrityViolationException persistenceException =
                new DataIntegrityViolationException("constraint violation", databaseViolation);
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(persistenceException);

        assertSame(persistenceException, assertThrows(DataIntegrityViolationException.class,
                () -> userService.registerUser(registration("Traveler@Example.com", "secure-pass-123"))));
    }

    @Test
    void loginWithCorrectPasswordReturnsSuccessAndNoPlaceholderToken() {
        String rawPassword = "secure-pass-123";
        User user = user("traveler@example.com", passwordEncoder.encode(rawPassword));
        when(userRepository.findByEmail("traveler@example.com")).thenReturn(Optional.of(user));

        LoginResponse response = userService.login(login("traveler@example.com", rawPassword));

        assertEquals("Login successful", response.getMessage());
        assertNull(response.getToken());
    }

    @Test
    void loginWithIncorrectPasswordUsesGenericFailure() {
        User user = user("traveler@example.com", passwordEncoder.encode("correct-password"));
        when(userRepository.findByEmail("traveler@example.com")).thenReturn(Optional.of(user));

        assertThrows(InvalidCredentialsException.class,
                () -> userService.login(login("traveler@example.com", "incorrect-password")));
    }

    @Test
    void loginWithUnknownEmailUsesSameGenericFailure() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class,
                () -> userService.login(login("unknown@example.com", "secure-pass-123")));
    }

    @Test
    void unknownEmailStillPerformsBCryptComparisonAgainstFixedDummyHash() {
        PasswordEncoder encoder = spy(new BCryptPasswordEncoder());
        UserServiceImpl service = new UserServiceImpl(userRepository, encoder);
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class,
                () -> service.login(login("unknown@example.com", "secure-pass-123")));

        verify(encoder).matches(eq("secure-pass-123"),
                eq("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy"));
    }

    @Test
    void loginNormalizesEmailBeforeLookup() {
        String rawPassword = "secure-pass-123";
        User user = user("traveler@example.com", passwordEncoder.encode(rawPassword));
        when(userRepository.findByEmail("traveler@example.com")).thenReturn(Optional.of(user));

        userService.login(login("  Traveler@Example.COM ", rawPassword));

        verify(userRepository).findByEmail("traveler@example.com");
    }

    private RegisterRequest registration(String email, String password) {
        RegisterRequest request = new RegisterRequest();
        request.setUserName("Traveler");
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }

    private LoginRequest login(String email, String password) {
        LoginRequest request = new LoginRequest();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }

    private User user(String email, String encodedPassword) {
        User user = new User();
        user.setEmail(email);
        user.setPassword(encodedPassword);
        user.setRole(Role.USER);
        return user;
    }
}
