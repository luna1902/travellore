package com.example.fp.dto;

import com.example.fp.util.EmailNormalizer;
import com.example.fp.validation.Utf8ByteLength;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LoginRequest {
    @NotBlank(message = "Email is required")
    @Email(message = "Please provide a valid email address")
    @Size(max = 254, message = "Email cannot exceed 254 characters")
    private String email;

    @NotBlank(message = "Password is required")
    @Utf8ByteLength
    private String password;

    public void setEmail(String email) {
        this.email = EmailNormalizer.normalize(email);
    }
}
