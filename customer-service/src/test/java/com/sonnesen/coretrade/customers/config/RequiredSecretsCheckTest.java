package com.sonnesen.coretrade.customers.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class RequiredSecretsCheckTest {

    @Test
    void foraDoDev_semAsSenhas_deveFalharListandoAsVariaveis() {
        MockEnvironment environment = new MockEnvironment().withProperty("SERVER_SSL_KEY_STORE_PASSWORD", "x");

        IllegalStateException error =
                assertThrows(IllegalStateException.class, () -> RequiredSecretsCheck.check(environment));

        assertEquals(
                "Variáveis obrigatórias ausentes fora do perfil dev: DB_PASS, "
                        + "SERVER_SSL_TRUST_STORE_PASSWORD. Defina-as no ambiente ou rode com o perfil dev "
                        + "(valores de desenvolvimento).",
                error.getMessage());
    }

    @Test
    void foraDoDev_comTodasAsSenhas_deveSeguir() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DB_PASS", "x")
                .withProperty("SERVER_SSL_KEY_STORE_PASSWORD", "x")
                .withProperty("SERVER_SSL_TRUST_STORE_PASSWORD", "x");

        assertDoesNotThrow(() -> RequiredSecretsCheck.check(environment));
    }

    @Test
    void perfilDev_naoExigeAsVariaveis() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");

        assertDoesNotThrow(() -> RequiredSecretsCheck.check(environment));
    }
}
