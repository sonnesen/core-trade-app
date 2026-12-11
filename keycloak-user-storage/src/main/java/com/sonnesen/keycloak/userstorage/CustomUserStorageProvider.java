package com.sonnesen.keycloak.userstorage;

import java.util.Map;
import java.util.stream.Stream;
import org.keycloak.component.ComponentModel;
import org.keycloak.credential.CredentialInput;
import org.keycloak.credential.CredentialInputValidator;
import org.keycloak.models.GroupModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.credential.PasswordCredentialModel;
import org.keycloak.storage.StorageId;
import org.keycloak.storage.UserStorageProvider;
import org.keycloak.storage.user.UserLookupProvider;
import org.keycloak.storage.user.UserQueryProvider;
import org.springframework.security.crypto.bcrypt.BCrypt;

/**
 * Provider read-only que federa usuários a partir da tabela {@code users.tb_users} via
 * {@link ExternalUserRepository}. Implementa apenas os SPIs necessários para login: consulta de
 * usuário por id/username/email e validação de senha. Não há suporte a criação de usuário nem
 * troca de senha (isso exigiria implementar {@code CredentialInputUpdater}).
 */
public class CustomUserStorageProvider
        implements UserStorageProvider, UserLookupProvider, UserQueryProvider, CredentialInputValidator {

    private final KeycloakSession session;
    private final ComponentModel model;
    private final ExternalUserRepository repository;

    public CustomUserStorageProvider(KeycloakSession session, ComponentModel model, ExternalUserRepository repository) {
        this.session = session;
        this.model = model;
        this.repository = repository;
    }

    // ---- UserLookupProvider ----
    @Override
    public UserModel getUserById(RealmModel realm, String id) {
        // O id recebido aqui já vem prefixado pelo Keycloak como "f:<componentId>:<externalId>"
        // (StorageId.keycloakId). É preciso extrair o id "cru" antes de consultar a nossa tabela.
        String externalId = StorageId.externalId(id);
        return repository
                .findById(externalId)
                .map(user -> toAdapter(realm, user))
                .orElse(null);
    }

    @Override
    public UserModel getUserByUsername(RealmModel realm, String username) {
        return repository
                .findByUsername(username)
                .map(user -> toAdapter(realm, user))
                .orElse(null);
    }

    @Override
    public UserModel getUserByEmail(RealmModel realm, String email) {
        return repository.findByEmail(email).map(user -> toAdapter(realm, user)).orElse(null);
    }

    // ---- UserQueryProvider (= UserQueryMethodsProvider + UserCountMethodsProvider no KC 26) ----
    @Override
    public int getUsersCount(RealmModel realm) {
        // O default de UserCountMethodsProvider.getUsersCount(RealmModel) lança
        // RuntimeException("Not implemented") em KC 26. Sem este override explícito, a tela de
        // Users do Admin Console (e qualquer chamada REST de contagem) quebra com 500.
        return repository.count();
    }

    @Override
    public Stream<UserModel> searchForUserStream(
            RealmModel realm, Map<String, String> params, Integer firstResult, Integer maxResults) {
        String search = params.getOrDefault(UserModel.SEARCH, params.get(UserModel.USERNAME));
        return repository.search(search, firstResult, maxResults).stream().map(user -> toAdapter(realm, user));
    }

    @Override
    public Stream<UserModel> getGroupMembersStream(
            RealmModel realm, GroupModel group, Integer firstResult, Integer maxResults) {
        // A tabela externa é um diretório plano de usuários (username/email/enabled), sem
        // conceito de grupo. O contrato do SPI exige um Stream não-nulo aqui, nunca uma exceção.
        return Stream.empty();
    }

    @Override
    public Stream<UserModel> searchForUserByUserAttributeStream(RealmModel realm, String attrName, String attrValue) {
        // Idem: não há atributos customizados nesta tabela.
        return Stream.empty();
    }

    // ---- CredentialInputValidator ----
    @Override
    public boolean supportsCredentialType(String credentialType) {
        return PasswordCredentialModel.TYPE.equals(credentialType);
    }

    @Override
    public boolean isConfiguredFor(RealmModel realm, UserModel user, String credentialType) {
        if (!supportsCredentialType(credentialType)) {
            return false;
        }
        String externalId = StorageId.externalId(user.getId());
        return repository.findPasswordHash(externalId).isPresent();
    }

    @Override
    public boolean isValid(RealmModel realm, UserModel user, CredentialInput input) {
        if (!supportsCredentialType(input.getType())) {
            return false;
        }
        String externalId = StorageId.externalId(user.getId());
        return repository
                .findPasswordHash(externalId)
                .map(hash -> BCrypt.checkpw(input.getChallengeResponse(), hash))
                .orElse(false);
    }

    // ---- Provider ----
    @Override
    public void close() {
        // O provider é instanciado por sessão (um por KeycloakSession), mas o pool de conexões
        // (HikariDataSource) é compartilhado entre todas as sessões e só deve ser fechado uma
        // única vez, em CustomUserStorageProviderFactory#close() - nunca aqui.
    }

    private ExternalUserAdapter toAdapter(RealmModel realm, ExternalUser user) {
        return new ExternalUserAdapter(session, realm, model, user.id(), user.username(), user.email(), user.enabled());
    }
}
