package com.chilis.survey.filler;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    @Bean("webClientCom")
    public WebClient webClientCom() {
        return WebClient.builder()
                .baseUrl("https://api.tattleapp.com")
                .build();
    }


    @Bean("webClientIo")
    public WebClient webClientIo() {
        return WebClient.builder()
                .baseUrl("https://api.tattleapp.io")
                .build();
    }

}
