package com.chilis.survey.filler;

import io.netty.channel.ChannelOption;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

import javax.net.ssl.SSLException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Slf4j
@Configuration
public class WebClientConfig {

    private static final int CONNECT_TIMEOUT_SECONDS = 10;
    private static final int READ_TIMEOUT_SECONDS = 30;
    private static final int WRITE_TIMEOUT_SECONDS = 30;
    private static final int MAX_PENDING_REQUESTS = 1000;
    private static final int MAX_CONNECTIONS = 500;

    @Bean("webClientCom")
    public WebClient webClientCom() {
        return WebClient.builder()
                .baseUrl("https://api.tattleapp.com")
                .clientConnector(new ReactorClientHttpConnector(httpClientWithTimeout()))
                .exchangeStrategies(exchangeStrategies())
                .build();
    }

    @Bean("webClientIo")
    public WebClient webClientIo() {
        return WebClient.builder()
                .baseUrl("https://api.tattleapp.io")
                .clientConnector(new ReactorClientHttpConnector(httpClientWithTimeout()))
                .exchangeStrategies(exchangeStrategies())
                .build();
    }

    private HttpClient httpClientWithTimeout() {
        return HttpClient.create(connectionProvider())
                .secure(sslSpec -> {
                    try {
                        sslSpec.sslContext(SslContextBuilder.forClient()
                                .trustManager(InsecureTrustManagerFactory.INSTANCE)
                                .build());
                    } catch (SSLException e) {
                        log.error("SSL configuration error", e);
                    }
                })
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_SECONDS * 1000)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .responseTimeout(Duration.ofSeconds(READ_TIMEOUT_SECONDS))
                .doOnConnected(connection -> {
                    connection.addHandlerLast(new ReadTimeoutHandler(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS));
                    connection.addHandlerLast(new WriteTimeoutHandler(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS));
                });
    }

    private ConnectionProvider connectionProvider() {
        return ConnectionProvider.builder("http-connection-pool")
                .maxConnections(MAX_CONNECTIONS)
                .maxIdleTime(Duration.ofSeconds(20))
                .maxLifeTime(Duration.ofMinutes(30))
                .pendingAcquireMaxCount(MAX_PENDING_REQUESTS)
                .pendingAcquireTimeout(Duration.ofSeconds(10))
                .build();
    }

    private ExchangeStrategies exchangeStrategies() {
        return ExchangeStrategies.builder()
                .codecs(configurer -> configurer.defaultCodecs()
                        .maxInMemorySize(1024 * 1024)) // 1MB buffer
                .build();
    }

}
