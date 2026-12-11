package com.sonnesen.keycloak.userstorage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.keycloak.component.ComponentModel;
import org.keycloak.credential.CredentialInput;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.credential.PasswordCredentialModel;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Cobre a lógica própria de {@link CustomUserStorageProvider}: extração do id externo a partir
 * do id prefixado do Keycloak (StorageId), validação de senha via bcrypt real (não mockado, para
 * garantir que o hash gerado por CustomUserStorageProviderTest bate com o que o SPI produziria em
 * produção), e o override de getUsersCount. Não sobe um Postgres real - ExternalUserRepository é
 * mockado, o foco aqui é o comportamento do provider em si.
 */
@ExtendWith(MockitoExtension.class)
class CustomUserStorageProviderTest {

    // Hash $2a$ de "secret123" gerado com jbcrypt 0.4, a biblioteca anterior (custo 4, propositalmente baixo para o
    // teste rodar
    // rápido - nunca usar custo tão baixo em produção).
    private static final String PASSWORD = "secret123";
    private static final String PASSWORD_HASH = "$2a$04$eCjZw1beLDKFfpUTq/24xeLQYolkJlkQXfOjiAw5WwhmiL.qefALO";
    private static final String COMPONENT_ID = "external-jdbc-users";
    private static final String EXTERNAL_ID = "abc-123";
    private static final String PREFIXED_ID = "f:" + COMPONENT_ID + ":" + EXTERNAL_ID;

    @Mock
    private ExternalUserRepository repository;

    @Mock
    private KeycloakSession session;

    @Mock
    private ComponentModel model;

    @Mock
    private RealmModel realm;

    private CustomUserStorageProvider provider;

    @BeforeEach
    void setUp() {
        provider = new CustomUserStorageProvider(session, model, repository);
    }

    @Test
    void isValidReturnsTrueForCorrectPassword() {
        UserModel user = userWithId(PREFIXED_ID);
        CredentialInput input = credentialInput(PasswordCredentialModel.TYPE, PASSWORD);
        when(repository.findPasswordHash(EXTERNAL_ID)).thenReturn(Optional.of(PASSWORD_HASH));

        assertTrue(provider.isValid(realm, user, input));
    }

    @Test
    void isValidReturnsFalseForWrongPassword() {
        UserModel user = userWithId(PREFIXED_ID);
        CredentialInput input = credentialInput(PasswordCredentialModel.TYPE, "wrong-password");
        when(repository.findPasswordHash(EXTERNAL_ID)).thenReturn(Optional.of(PASSWORD_HASH));

        assertFalse(provider.isValid(realm, user, input));
    }

    // Hash gerado pelo BCryptPasswordEncoder do user-service (spring-security-crypto 7.1.0, custo
    // padrão 10), para "S3nha-do-user-service!". É o formato que de fato chega à tabela: o SPI
    // precisa validá-lo qualquer que seja a biblioteca bcrypt usada aqui.
    @Test
    void isValidAcceptsHashFromUserServiceEncoder() {
        UserModel user = userWithId(PREFIXED_ID);
        CredentialInput input = credentialInput(PasswordCredentialModel.TYPE, "S3nha-do-user-service!");
        when(repository.findPasswordHash(EXTERNAL_ID))
                .thenReturn(Optional.of("$2a$10$BoqMJ3BweZok0LqXa7.QaeK3/Dm0F2.0.GiCpcuIf63j82qLX/JTi"));

        assertTrue(provider.isValid(realm, user, input));
    }

    @Test
    void isValidAcceptsBcrypt2bPrefix() {
        // $2b$ (e $2y$) é o mesmo algoritmo com outro prefixo; o jbcrypt 0.4 lançava "Invalid salt revision".
        UserModel user = userWithId(PREFIXED_ID);
        CredentialInput input = credentialInput(PasswordCredentialModel.TYPE, "S3nha-do-user-service!");
        when(repository.findPasswordHash(EXTERNAL_ID))
                .thenReturn(Optional.of("$2b$10$BoqMJ3BweZok0LqXa7.QaeK3/Dm0F2.0.GiCpcuIf63j82qLX/JTi"));

        assertTrue(provider.isValid(realm, user, input));
    }

    @Test
    void isValidThrowsWhenStoredHashIsNotBcrypt() {
        // Comportamento atual: hash corrompido na tabela não vira "senha errada", vira exceção.
        UserModel user = userWithId(PREFIXED_ID);
        CredentialInput input = credentialInput(PasswordCredentialModel.TYPE, PASSWORD);
        when(repository.findPasswordHash(EXTERNAL_ID)).thenReturn(Optional.of("not-a-hash"));

        assertThrows(IllegalArgumentException.class, () -> provider.isValid(realm, user, input));
    }

    @Test
    void isValidReturnsFalseWhenUnsupportedCredentialType() {
        // Tipo não suportado é rejeitado antes de qualquer acesso a user.getId()/repositório -
        // por isso o mock de UserModel aqui nem precisa ter getId() stubado.
        UserModel user = mock(UserModel.class);
        CredentialInput input = credentialInput("otp", "123456");

        assertFalse(provider.isValid(realm, user, input));
    }

    @Test
    void getUserByIdExtractsExternalIdBeforeQueryingRepository() {
        when(repository.findById(EXTERNAL_ID))
                .thenReturn(Optional.of(new ExternalUser(EXTERNAL_ID, "alice", "alice@example.com", true)));

        UserModel result = provider.getUserById(realm, PREFIXED_ID);

        assertNotNull(result);
        assertEquals("alice", result.getUsername());
        assertEquals("alice@example.com", result.getEmail());
    }

    @Test
    void getUserByIdReturnsNullWhenNotFound() {
        when(repository.findById(EXTERNAL_ID)).thenReturn(Optional.empty());

        assertNull(provider.getUserById(realm, PREFIXED_ID));
    }

    @Test
    void getUsersCountDelegatesToRepository() {
        when(repository.count()).thenReturn(42);

        assertEquals(42, provider.getUsersCount(realm));
    }

    @Test
    void getUserByUsernameReturnsAdapterWhenFound() {
        when(repository.findByUsername("alice"))
                .thenReturn(Optional.of(new ExternalUser(EXTERNAL_ID, "alice", "alice@example.com", true)));

        UserModel result = provider.getUserByUsername(realm, "alice");

        assertNotNull(result);
        assertEquals("alice@example.com", result.getEmail());
    }

    @Test
    void getUserByEmailReturnsNullWhenNotFound() {
        when(repository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertNull(provider.getUserByEmail(realm, "nobody@example.com"));
    }

    @Test
    void searchForUserStreamUsesSearchParam() {
        when(repository.search("ali", 0, 10))
                .thenReturn(List.of(new ExternalUser(EXTERNAL_ID, "alice", "alice@example.com", true)));

        List<UserModel> result = provider.searchForUserStream(realm, Map.of(UserModel.SEARCH, "ali"), 0, 10)
                .toList();

        assertEquals(1, result.size());
        assertEquals("alice", result.get(0).getUsername());
    }

    @Test
    void searchForUserStreamFallsBackToUsernameParam() {
        // Sem "search" (ex.: busca por username exato do Keycloak), usa o parâmetro "username".
        when(repository.search("alice", 0, 10)).thenReturn(List.of());

        assertEquals(
                0,
                provider.searchForUserStream(realm, Map.of(UserModel.USERNAME, "alice"), 0, 10)
                        .count());
    }

    @Test
    void isConfiguredForPasswordOnlyWhenHashExists() {
        UserModel user = userWithId(PREFIXED_ID);
        when(repository.findPasswordHash(EXTERNAL_ID)).thenReturn(Optional.of(PASSWORD_HASH));

        assertTrue(provider.isConfiguredFor(realm, user, PasswordCredentialModel.TYPE));
        assertFalse(provider.isConfiguredFor(realm, mock(UserModel.class), "otp"));
    }

    private UserModel userWithId(String id) {
        UserModel user = mock(UserModel.class);
        when(user.getId()).thenReturn(id);
        return user;
    }

    private CredentialInput credentialInput(String type, String challengeResponse) {
        CredentialInput input = mock(CredentialInput.class);
        when(input.getType()).thenReturn(type);
        if (!"otp".equals(type)) {
            when(input.getChallengeResponse()).thenReturn(challengeResponse);
        }
        return input;
    }
}
