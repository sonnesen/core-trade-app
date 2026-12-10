package com.sonnesen.coretrade.users.dto;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank @Size(min = 3, max = 255) String username,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password) {

    /** Limite do bcrypt: o BCryptPasswordEncoder recusa senhas acima disso (IllegalArgumentException). */
    static final int BCRYPT_MAX_PASSWORD_BYTES = 72;

    // O limite do bcrypt é em bytes, não em caracteres: 40 caracteres acentuados já passam de 72
    // bytes em UTF-8. Validado aqui para virar 400, em vez de 500 no UserService.
    @AssertTrue(message = "password must be at most 72 bytes in UTF-8")
    boolean isPasswordWithinBcryptLimit() {
        return password == null
                || password.getBytes(StandardCharsets.UTF_8).length <= BCRYPT_MAX_PASSWORD_BYTES;
    }
}
