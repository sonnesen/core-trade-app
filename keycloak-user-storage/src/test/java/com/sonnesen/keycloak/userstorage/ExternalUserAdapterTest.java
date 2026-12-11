package com.sonnesen.keycloak.userstorage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.keycloak.common.util.MultivaluedHashMap;
import org.keycloak.component.ComponentModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.storage.federated.UserFederatedStorageProvider;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Fixa o comportamento de {@link ExternalUserAdapter}: o que o Keycloak enxerga de um usuário
 * vindo de users.tb_users. Os overrides existem para o Direct Grant não falhar com "Account is
 * not fully set up" (perfil, e-mail verificado e required actions).
 */
@ExtendWith(MockitoExtension.class)
class ExternalUserAdapterTest {

    private static final String COMPONENT_ID = "external-jdbc-users";
    private static final String EXTERNAL_ID = "abc-123";

    @Mock
    private KeycloakSession session;

    @Mock
    private RealmModel realm;

    @Mock
    private UserFederatedStorageProvider federatedStorage;

    private ComponentModel model;

    @BeforeEach
    void setUp() {
        model = new ComponentModel();
        model.setId(COMPONENT_ID);
    }

    @Test
    void getId_devePrefixarOIdExternoComOComponente() {
        assertEquals(
                "f:" + COMPONENT_ID + ":" + EXTERNAL_ID,
                adapter(EXTERNAL_ID, "alice@example.com").getId());
    }

    @Test
    void deveExporOsDadosDaTabelaExterna() {
        ExternalUserAdapter adapter =
                new ExternalUserAdapter(session, realm, model, EXTERNAL_ID, "alice", "alice@example.com", false);

        assertEquals("alice", adapter.getUsername());
        assertEquals("alice@example.com", adapter.getEmail());
        assertEquals(false, adapter.isEnabled());
    }

    @Test
    void nomeESobrenome_saoPlaceholdersNaoVazios() {
        ExternalUserAdapter adapter = adapter(EXTERNAL_ID, "alice@example.com");

        assertEquals("alice", adapter.getFirstName());
        assertEquals("External", adapter.getLastName());
    }

    @Test
    void emailSempreVerificado_eSemRequiredActions() {
        ExternalUserAdapter adapter = adapter(EXTERNAL_ID, "alice@example.com");

        assertTrue(adapter.isEmailVerified());
        assertEquals(0, adapter.getRequiredActionsStream().count());
    }

    @Test
    void setUsername_eNoOp() {
        ExternalUserAdapter adapter = adapter(EXTERNAL_ID, "alice@example.com");

        adapter.setUsername("outro");

        assertEquals("alice", adapter.getUsername());
    }

    @Test
    void getAttributes_deveSobrescreverCamposDaTabelaEPreservarAtributosFederados() {
        MultivaluedHashMap<String, String> stored = new MultivaluedHashMap<>();
        stored.add("department", "sales");
        stored.add(UserModel.EMAIL, "valor-antigo@example.com");
        givenFederatedAttributes(stored);

        Map<String, List<String>> attributes =
                adapter(EXTERNAL_ID, "alice@example.com").getAttributes();

        assertEquals(List.of("alice"), attributes.get(UserModel.USERNAME));
        assertEquals(List.of("alice@example.com"), attributes.get(UserModel.EMAIL));
        assertEquals(List.of("alice"), attributes.get(UserModel.FIRST_NAME));
        assertEquals(List.of("External"), attributes.get(UserModel.LAST_NAME));
        assertEquals(List.of("sales"), attributes.get("department"));
    }

    @Test
    void getAttributes_devePreencherCamposDaTabela_quandoNaoHaAtributosFederados() {
        givenFederatedAttributes(null);

        Map<String, List<String>> attributes =
                adapter(EXTERNAL_ID, "alice@example.com").getAttributes();

        assertEquals(List.of("alice"), attributes.get(UserModel.USERNAME));
        assertEquals(List.of("alice@example.com"), attributes.get(UserModel.EMAIL));
    }

    @Test
    void equalsEHashCode_devemSeBasearSoNoStorageId() {
        ExternalUserAdapter alice = adapter(EXTERNAL_ID, "alice@example.com");
        ExternalUserAdapter mesmoIdOutroEmail = adapter(EXTERNAL_ID, "outro@example.com");
        ExternalUserAdapter outroId = adapter("xyz-789", "alice@example.com");

        assertEquals(alice, alice);
        assertEquals(alice, mesmoIdOutroEmail);
        assertEquals(alice.hashCode(), mesmoIdOutroEmail.hashCode());
        assertNotEquals(alice, outroId);
        assertNotEquals(alice, "f:" + COMPONENT_ID + ":" + EXTERNAL_ID);
    }

    private void givenFederatedAttributes(MultivaluedHashMap<String, String> attributes) {
        when(session.getProvider(UserFederatedStorageProvider.class)).thenReturn(federatedStorage);
        when(federatedStorage.getAttributes(realm, "f:" + COMPONENT_ID + ":" + EXTERNAL_ID))
                .thenReturn(attributes);
    }

    private ExternalUserAdapter adapter(String id, String email) {
        return new ExternalUserAdapter(session, realm, model, id, "alice", email, true);
    }
}
