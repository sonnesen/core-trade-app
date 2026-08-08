package com.sonnesen.keycloak.userstorage;

import org.jboss.logging.Logger;
import org.keycloak.Config;
import org.keycloak.component.ComponentModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.storage.UserStorageProviderFactory;

import com.zaxxer.hikari.HikariDataSource;

/**
 * Factory do provider. O Keycloak mantém uma única instância desta classe por servidor (é ela
 * quem fica registrada no ServiceLoader), enquanto {@link CustomUserStorageProvider} é
 * instanciado uma vez por {@link KeycloakSession} (tipicamente por requisição). Por isso o pool
 * de conexões HikariCP nasce aqui, em {@link #postInit}, e não dentro de {@link #create} - se
 * fosse criado por sessão, cada requisição abriria um pool novo e esgotaria as conexões do
 * Postgres em minutos.
 */
public class CustomUserStorageProviderFactory implements UserStorageProviderFactory<CustomUserStorageProvider> {

    private static final Logger LOG = Logger.getLogger(CustomUserStorageProviderFactory.class);

    public static final String PROVIDER_ID = "external-jdbc-user-storage";

    private HikariDataSource dataSource;
    private ExternalUserRepository repository;

    @Override
    public String getId() {
        return PROVIDER_ID;
    }

    @Override
    public void init(Config.Scope config) {
        // Sem configuração via Config.Scope neste provider: a conexão com o banco é resolvida
        // inteiramente a partir de variáveis de ambiente em DatabaseConfiguration, lidas em
        // postInit() (que roda depois de init(), uma única vez, no boot do servidor).
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        LOG.infof("Inicializando pool de conexões do provider %s", PROVIDER_ID);
        this.dataSource = DatabaseConfiguration.createDataSource();
        this.repository = new ExternalUserRepository(dataSource);
    }

    @Override
    public CustomUserStorageProvider create(KeycloakSession session, ComponentModel model) {
        return new CustomUserStorageProvider(session, model, repository);
    }

    @Override
    public void close() {
        if (dataSource != null) {
            LOG.infof("Encerrando pool de conexões do provider %s", PROVIDER_ID);
            dataSource.close();
        }
    }

    @Override
    public String getHelpText() {
        return "Provider read-only de usuários via JDBC/HikariCP contra a tabela users.tb_users.";
    }
}
