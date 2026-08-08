package com.sonnesen.coretrade.users.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record UpdateUserRequest(
        @NotBlank @Email String email,
        @NotNull Boolean enabled) {
}
