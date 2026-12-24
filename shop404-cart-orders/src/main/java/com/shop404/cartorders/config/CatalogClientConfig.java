package com.shop404.cartorders.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

@Configuration
public class CatalogClientConfig {
    @Bean WebClient catalogWebClient(@Value("${catalog.base-url}") String baseUrl,
            @Value("${catalog.connect-timeout:3s}") Duration connectTimeout,
            @Value("${catalog.read-timeout:5s}") Duration readTimeout) {
        HttpClient client = HttpClient.create().option(io.netty.channel.ChannelOption.CONNECT_TIMEOUT_MILLIS,
                Math.toIntExact(connectTimeout.toMillis())).responseTimeout(readTimeout);
        return WebClient.builder().baseUrl(baseUrl).clientConnector(new ReactorClientHttpConnector(client)).build();
    }
}
