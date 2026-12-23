package com.groupbuy.auth;

import com.groupbuy.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max = 120) String fullName,
        @NotBlank @Email String email,
        @Pattern(regexp = "^[0-9+\\- ]{10,15}$", message = "Invalid phone number") String phone,
        @NotBlank @Size(min = 8, max = 72, message = "Password must be 8-72 characters") String password,
        Role role) {
}
