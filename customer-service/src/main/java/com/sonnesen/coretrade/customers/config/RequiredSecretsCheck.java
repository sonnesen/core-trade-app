package com.sonnesen.coretrade.customers.config;

import java.util.List;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Fora do perfil {@code dev}, as senhas não têm valor padrão no {@code application.yml}. Sem as
 * variáveis, o Spring usaria o próprio texto {@code ${DB_PASS}} como senha e o serviço cairia com
 * erros enganosos ("keystore password was incorrect", falha de conexão com o banco). Esta checagem
 * para a inicialização antes disso, dizendo quais variáveis faltam.
 *
 * <p>É um {@link BeanFactoryPostProcessor} porque roda no início do refresh: depois de todas as
 * fontes de propriedades estarem prontas (inclusive as dos testes) e antes do servidor HTTPS e do
 * DataSource serem criados.
 */
@Component
public class RequiredSecretsCheck implements BeanFactoryPostProcessor, EnvironmentAware {

    static final List<String> REQUIRED = List.of(
            "DB_PASS", "SERVER_SSL_KEY_STORE_PASSWORD", "SERVER_SSL_TRUST_STORE_PASSWORD");

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        check(environment);
    }

    static void check(Environment environment) {
        if (environment.matchesProfiles("dev")) {
            return; // application-dev.yml traz os valores de desenvolvimento
        }
        List<String> missing = REQUIRED.stream()
                .filter(name -> !environment.containsProperty(name))
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Variáveis obrigatórias ausentes fora do perfil dev: "
                    + String.join(", ", missing)
                    + ". Defina-as no ambiente ou rode com o perfil dev (valores de desenvolvimento).");
        }
    }
}
