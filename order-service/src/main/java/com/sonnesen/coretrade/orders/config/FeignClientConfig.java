package com.sonnesen.coretrade.orders.config;

import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import feign.Client;
import feign.hc5.ApacheHttp5Client;

@Configuration
public class FeignClientConfig {

    @Bean
    Client feignClient(CloseableHttpClient httpClient) {
        return new ApacheHttp5Client(httpClient);
    }

    // O forward do JWT do chamador pro customer-service já é feito por
    // security.JwtForwardingInterceptor (um @Component RequestInterceptor auto-registrado pelo
    // Spring Cloud OpenFeign) - não precisa de um segundo interceptor aqui.
}
