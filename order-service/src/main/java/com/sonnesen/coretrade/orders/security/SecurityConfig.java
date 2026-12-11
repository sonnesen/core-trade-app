package com.sonnesen.coretrade.orders.security;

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
                        // Leitura exige o mesmo papel da escrita.
                        .requestMatchers(HttpMethod.GET, "/v1/orders/**")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        // Gerenciar pedido é operação de negócio do dia a dia, mesmo racional usado
                        // no customer-service.
                        .requestMatchers(HttpMethod.POST, "/v1/orders/**")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers(HttpMethod.PUT, "/v1/orders/**")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers(HttpMethod.DELETE, "/v1/orders/**")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        .anyRequest()
                        .authenticated())
                .oauth2ResourceServer(
                        oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(customJwtAuthenticationConverter())))
                .csrf(AbstractHttpConfigurer::disable);

        return http.build();
    }
}
