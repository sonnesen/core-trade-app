package com.sonnesen.keycloak.userstorage;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.keycloak.component.ComponentModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.storage.StorageId;
import org.keycloak.storage.adapter.AbstractUserAdapterFederatedStorage;

public class ExternalUserAdapter extends AbstractUserAdapterFederatedStorage {

    private final String username;
    private final String email;
    private final boolean enabled;

    public ExternalUserAdapter(
            KeycloakSession session,
            RealmModel realm,
            ComponentModel model,
            String id,
            String username,
            String email,
            boolean enabled) {
        super(session, realm, model);
        this.storageId = new StorageId(model.getId(), id);
        this.username = username;
        this.email = email;
        this.enabled = enabled;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public void setUsername(String username) {
        // No-op, não throw: o VERIFY_PROFILE required action (evaluateTriggers) reconstrói e
        // "valida" o perfil do usuário a cada login, o que internamente passa pelos setters do
        // UserModel mesmo quando o valor não muda. Uma ReadOnlyException aqui não é um
        // ValidationException, então escapa do catch esperado e o Direct Grant inteiro falha com
        // "Account is not fully set up" antes mesmo de validar a senha corretamente. Como o
        // valor nunca muda de fato (vem sempre do banco externo a cada consulta), ignorar
        // silenciosamente é seguro.
    }

    @Override
    public String getEmail() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public String getFirstName() {
        // A tabela externa não tem colunas de nome/sobrenome (só username/email/enabled). O
        // User Profile padrão do realm marca firstName/lastName como "required" (não podem
        // ficar em branco); sem eles, a validação silenciosa do VERIFY_PROFILE falha e o Direct
        // Grant retorna "Account is not fully set up" mesmo com a senha correta - mesmo esses
        // campos não aparecendo como obrigatórios no Admin Console. Usamos placeholders não
        // vazios até (se algum dia for necessário) a tabela ganhar colunas reais de nome.
        return username;
    }

    @Override
    public String getLastName() {
        return "External";
    }

    @Override
    public boolean isEmailVerified() {
        // AbstractUserAdapterFederatedStorage#isEmailVerified() lê um atributo do federated
        // storage que nunca foi setado para estes usuários (eles nunca passaram pelo fluxo de
        // registro/verificação do próprio Keycloak) e, sem override, resulta em false. Isso faz
        // o Direct Grant falhar com "Account is not fully set up" mesmo com a senha certa, já
        // que esse fluxo não suporta ações interativas como verificação de e-mail. Como estes
        // usuários já são considerados válidos na fonte externa, tratamos o e-mail como
        // verificado por definição.
        return true;
    }

    @Override
    public Map<String, List<String>> getAttributes() {
        // Este é o ponto-chave que os overrides de getFirstName()/getLastName()/getEmail()
        // acima NÃO cobrem: AbstractUserAdapterFederatedStorage#getAttributes() lê
        // firstName/lastName/username/email diretamente do UserFederatedStorage (a tabela
        // fed_user_attribute), não através dos nossos getters - e como nunca escrevemos nada
        // lá, o mapa vinha com essas chaves nulas/ausentes. O subsistema de User Profile
        // (usado pelo required action VERIFY_PROFILE a cada login) valida via este mapa, não
        // via chamadas diretas aos getters, então sem este override o Direct Grant falhava
        // com "Account is not fully set up" mesmo com todos os getters corretos. Partimos do
        // mapa padrão (preserva eventuais atributos customizados reais do federated storage) e
        // sobrescrevemos só as chaves que esta tabela externa realmente possui.
        Map<String, List<String>> attributes = super.getAttributes();
        attributes.put(UserModel.USERNAME, List.of(username));
        attributes.put(UserModel.EMAIL, List.of(email));
        attributes.put(UserModel.FIRST_NAME, List.of(getFirstName()));
        attributes.put(UserModel.LAST_NAME, List.of(getLastName()));
        return attributes;
    }

    @Override
    public Stream<String> getRequiredActionsStream() {
        // O default de AbstractUserAdapterFederatedStorage delega para o UserFederatedStorage
        // (org.keycloak.storage.federated.UserFederatedStorageProvider). Diagnóstico: o Direct
        // Grant falhava com "Account is not fully set up" mesmo com senha correta e perfil
        // completo, e o ResourceOwnerPasswordCredentialsGrantType do Keycloak barra o token
        // exatamente quando user.getRequiredActionsStream().count() > 0. Sobrescrevemos aqui de
        // forma explícita para eliminar qualquer ambiguidade: esta tabela externa não tem
        // conceito de required actions - usuários vindos dela são sempre considerados prontos.
        return Stream.empty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }

        if (!(o instanceof ExternalUserAdapter other)) {
            return false;
        }

        return storageId.equals(other.storageId);
    }

    @Override
    public int hashCode() {
        return storageId.hashCode();
    }
}
