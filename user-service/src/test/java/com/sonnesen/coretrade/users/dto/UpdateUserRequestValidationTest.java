package com.sonnesen.coretrade.users.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * users.tb_users.email é VARCHAR(255). Sem limite no request, um e-mail maior chegava ao banco
 * ("value too long"), virava DataIntegrityViolationException e o handler respondia 409
 * "Username or email already in use" - mensagem errada para um erro de validação.
 */
class UpdateUserRequestValidationTest {

    private static final String DOMINIO = "@example.com";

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
    void emailCom255Caracteres_deveSerAceito() {
        assertTrue(validator
                .validate(new UpdateUserRequest(emailValidoComTamanho(255), true))
                .isEmpty());
    }

    @Test
    void emailComMaisDe255Caracteres_deveSerRejeitado() {
        assertFalse(validator
                .validate(new UpdateUserRequest(emailValidoComTamanho(256), true))
                .isEmpty());
    }

    @Test
    void emailValidoCurto_deveSerAceito() {
        assertTrue(validator
                .validate(new UpdateUserRequest("alice" + DOMINIO, true))
                .isEmpty());
    }

    /**
     * E-mail sintaticamente válido para o @Email com o tamanho pedido: parte local de 64
     * caracteres e domínio em rótulos de até 63 caracteres (limites do próprio @Email).
     */
    private static String emailValidoComTamanho(int tamanho) {
        StringBuilder email = new StringBuilder("a".repeat(64)).append('@');
        int restante = tamanho - email.length() - ".com".length();
        while (restante > 0) {
            int rotulo = Math.min(63, restante);
            if (restante - rotulo == 1) {
                rotulo--; // evita sobrar só o ponto, sem rótulo depois dele
            }
            email.append("b".repeat(rotulo));
            restante -= rotulo;
            if (restante > 0) {
                email.append('.');
                restante--;
            }
        }
        String resultado = email.append(".com").toString();
        if (resultado.length() != tamanho) {
            throw new IllegalStateException("tamanho gerado " + resultado.length() + " != " + tamanho);
        }
        return resultado;
    }
}
