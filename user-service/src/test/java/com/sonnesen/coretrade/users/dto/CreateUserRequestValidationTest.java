package com.sonnesen.coretrade.users.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * O BCryptPasswordEncoder recusa senhas com mais de 72 bytes (IllegalArgumentException). A
 * validação do request precisa barrar essas senhas antes, com 400, em vez de deixar a exceção
 * virar 500 no UserService.
 */
class CreateUserRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void senhaCom72Bytes_deveSerAceita() {
        assertTrue(validator.validate(request("a".repeat(72))).isEmpty());
    }

    @Test
    void senhaComMaisDe72Caracteres_deveSerRejeitada() {
        assertFalse(validator.validate(request("a".repeat(80))).isEmpty());
    }

    @Test
    void senhaCurtaEmCaracteresMasComMaisDe72Bytes_deveSerRejeitada() {
        // 40 caracteres "ç" = 80 bytes em UTF-8: passa num limite só de caracteres.
        assertFalse(validator.validate(request("ç".repeat(40))).isEmpty());
    }

    private static CreateUserRequest request(String password) {
        return new CreateUserRequest("alice", "alice@example.com", password);
    }
}
