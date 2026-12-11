package com.sonnesen.coretrade.customers.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    CustomJwtAuthenticationConverter customJwtAuthenticationConverter() {
        return new CustomJwtAuthenticationConverter();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http.authorizeHttpRequests(authz -> authz.requestMatchers("/actuator/health", "/actuator/info")
                        .permitAll()
                        // Leitura exige o mesmo papel da escrita: a listagem expõe e-mail e telefone dos clientes.
                        .requestMatchers(HttpMethod.GET, "/v1/customers/**")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        // Gerenciar clientes é operação de negócio do dia a dia, não só
                        // administrativa - por isso ADMIN ou OPERATOR, diferente do user-service
                        // (gestão de contas de acesso, mais sensível, só ADMIN).
                        .requestMatchers(HttpMethod.POST, "/v1/customers/**")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers(HttpMethod.PUT, "/v1/customers/**")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers(HttpMethod.DELETE, "/v1/customers/**")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        .anyRequest()
                        .authenticated())
                .oauth2ResourceServer(
                        oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(customJwtAuthenticationConverter())))
                .csrf(AbstractHttpConfigurer::disable);

        return http.build();
    }
}
