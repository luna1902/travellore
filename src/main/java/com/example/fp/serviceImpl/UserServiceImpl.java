package com.example.fp.serviceImpl;

import com.example.fp.dto.LoginRequest;
import com.example.fp.dto.LoginResponse;
import com.example.fp.dto.RegisterRequest;
import com.example.fp.entity.User;
import com.example.fp.enums.Role;
import com.example.fp.exception.EmailAlreadyRegisteredException;
import com.example.fp.exception.InvalidCredentialsException;
import com.example.fp.repository.UserRepository;
import com.example.fp.service.UserService;
import com.example.fp.util.EmailNormalizer;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Set;

@Service
public class UserServiceImpl implements UserService {

    private static final String DUMMY_PASSWORD_HASH =
            "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private static final Set<String> EMAIL_UNIQUE_CONSTRAINT_NAMES = Set.of(
            "uk_users_email",
            // Existing PostgreSQL schema also contains this legacy unique constraint on users.email.
            "uk6dotkott2kjsp8vw4d0m25fb7"
    );

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public String registerUser(RegisterRequest registerRequest) {
        String email = EmailNormalizer.normalize(registerRequest.getEmail());
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }

        User user = new User();
        user.setUserName(registerRequest.getUserName());
        user.setPassword(passwordEncoder.encode(registerRequest.getPassword()));
        user.setEmail(email);
        user.setRole(Role.USER);

        try {
            // Flush here so a concurrent duplicate is detected while it can be translated to 409.
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            if (isEmailUniqueConstraintViolation(exception)) {
                throw new EmailAlreadyRegisteredException();
            }
            throw exception;
        }

        return "User registered successfully";
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest loginRequest) {
        Optional<User> userOptional = userRepository.findByEmail(EmailNormalizer.normalize(loginRequest.getEmail()));
        if (userOptional.isEmpty()) {
            passwordEncoder.matches(loginRequest.getPassword(), DUMMY_PASSWORD_HASH);
            throw new InvalidCredentialsException();
        }

        User user = userOptional.get();
        if (!passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
            throw new InvalidCredentialsException();
        }

        // JWT issuance is deferred; retain the token field for the upcoming integration.
        return new LoginResponse("Login successful", null);
    }

    private boolean isEmailUniqueConstraintViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException constraintViolation
                    && constraintViolation.getConstraintName() != null
                    && EMAIL_UNIQUE_CONSTRAINT_NAMES.stream()
                    .anyMatch(name -> name.equalsIgnoreCase(constraintViolation.getConstraintName()))) {
                return true;
            }
        }
        return false;
    }

}
