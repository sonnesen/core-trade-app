package com.sonnesen.coretrade.users.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sonnesen.coretrade.users.security.SecurityConfig;
import com.sonnesen.coretrade.users.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Tradução de violações de integridade do banco em
 * {@link com.sonnesen.coretrade.users.exception.GlobalExceptionHandler}: só a violação de unicidade
 * (DuplicateKeyException, SQLState 23505) é "já em uso"; as demais são dado inválido.
 */
@WebMvcTest(UserController.class)
@Import(SecurityConfig.class)
class UserControllerErrorHandlingTest {

    private static final String BODY = """
            {"username":"ana","email":"ana@example.com","password":"Password123!"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService service;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void post_violacaoDeUnicidade_deveRetornar409() throws Exception {
        when(service.create(any()))
                .thenThrow(new DuplicateKeyException("duplicate key value violates unique constraint"));

        mockMvc.perform(post("/v1/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void post_outraViolacaoDeIntegridade_deveRetornar400SemDizerQueJaEstaEmUso() throws Exception {
        when(service.create(any()))
                .thenThrow(new DataIntegrityViolationException("value too long for type character varying(255)"));

        mockMvc.perform(post("/v1/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Request data violates a database constraint"));
    }

    @Test
    void post_corpoInvalido_detailsDizCampoEMensagemSemInternos() throws Exception {
        // details deve ser "campo: mensagem", sem o nome do objeto Java, códigos internos nem o
        // valor rejeitado (que, numa senha, devolveria o segredo ao cliente e aos logs de proxy).
        mockMvc.perform(post("/v1/users")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"alice","email":"alice@example.com","password":"curta7!"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.length()").value(1))
                .andExpect(jsonPath("$.details[0]").value(startsWith("password: ")))
                .andExpect(jsonPath("$.details[0]").value(not(containsString("createUserRequest"))))
                .andExpect(jsonPath("$.details[0]").value(not(containsString("rejected value"))))
                .andExpect(jsonPath("$.details[0]").value(not(containsString("curta7!"))));
    }
}
