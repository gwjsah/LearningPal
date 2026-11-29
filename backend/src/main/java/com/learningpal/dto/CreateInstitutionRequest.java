package com.learningpal.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Super Admin request payload to provision a new educational institution along with its primary administrator.
 */
public record CreateInstitutionRequest(
        @NotBlank(message = "Institution name is required")
        @Size(max = 150, message = "Institution name must be 150 characters or fewer")
        String name,

        @Size(max = 64, message = "Institution code must be 64 characters or fewer")
        String code, // Optional; generated if omitted

        @NotBlank(message = "Admin full name is required")
        @Size(max = 120, message = "Admin full name must be 120 characters or fewer")
        String adminFullName,

        @NotBlank(message = "Admin email is required")
        @Email(message = "A valid admin email is required")
        @Size(max = 254, message = "Admin email must be 254 characters or fewer")
        String adminEmail,

        @NotBlank(message = "Admin password is required")
        @Pattern(
                regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
                message = "Password needs at least one letter and one number and must be 8+ characters"
        )
        String adminPassword
) {
}

