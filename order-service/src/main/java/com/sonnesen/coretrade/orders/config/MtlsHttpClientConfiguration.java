package com.sonnesen.coretrade.orders.config;

import javax.net.ssl.SSLContext;

import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.DefaultClientTlsStrategy;
import org.apache.hc.client5.http.ssl.TlsSocketStrategy;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.boot.ssl.SslBundles;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MtlsHttpClientConfiguration {

    @Bean
    CloseableHttpClient closeableHttpClient(SslBundles sslBundles) {
        SslBundle bundle = sslBundles.getBundle("customer-service");

        SSLContext sslContext = bundle.createSslContext();

        TlsSocketStrategy tlsStrategy = new DefaultClientTlsStrategy(sslContext);

        PoolingHttpClientConnectionManager connectionManager = PoolingHttpClientConnectionManagerBuilder.create()
                .setTlsSocketStrategy(tlsStrategy)
                .build();

        return HttpClients.custom()
                .setConnectionManager(connectionManager)
                .build();
    }
}
