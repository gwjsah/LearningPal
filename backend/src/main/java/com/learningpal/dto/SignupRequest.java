package com.learningpal.dto;

import com.learningpal.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Incoming request payload for public user signup.
 * Requires a valid institution code so every user is tied to an institution.
 */
public class SignupRequest {

    @NotBlank(message = "Full name is required")
    @Size(max = 120, message = "Full name must be 120 characters or fewer")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "A valid email address is required")
    @Size(max = 254, message = "Email must be 254 characters or fewer")
    private String email;

    @NotBlank(message = "Password is required")
    @Pattern(
        regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,72}$",
        message = "Password needs at least one letter and one number"
    )
    private String password;

    @NotNull(message = "Role is required")
    private Role role;

    @NotBlank(message = "Institution code is required")
    @Size(max = 64, message = "Institution code must be 64 characters or fewer")
    private String institutionCode;

    private String palName;
    private String palStyle;
    private String palColor;

    public SignupRequest() {
    }

    public SignupRequest(String fullName, String email, String password, Role role) {
        this(fullName, email, password, role, "PILOT-2026");
    }

    public SignupRequest(String fullName, String email, String password, Role role, String institutionCode) {
        this.fullName = fullName;
        this.email = email;
        this.password = password;
        this.role = role;
        this.institutionCode = institutionCode;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public String getInstitutionCode() {
        return institutionCode;
    }

    public void setInstitutionCode(String institutionCode) {
        this.institutionCode = institutionCode;
    }

    public String getPalName() {
        return palName;
    }

    public void setPalName(String palName) {
        this.palName = palName;
    }

    public String getPalStyle() {
        return palStyle;
    }

    public void setPalStyle(String palStyle) {
        this.palStyle = palStyle;
    }

    public String getPalColor() {
        return palColor;
    }

    public void setPalColor(String palColor) {
        this.palColor = palColor;
    }
}
