package com.sonnesen.coretrade.orders.security;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component
public class JwtForwardingInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate requestTemplate) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication instanceof JwtAuthenticationToken jwtauthenticationtoken) {
            Jwt jwt = jwtauthenticationtoken.getToken();
            String jwtToken = jwt.getTokenValue();

            requestTemplate.header("Authorization", "Bearer " + jwtToken);
        }
    }
}
