package com.briefready.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * Configures Spring {@link RestClient} with bounded timeouts for outbound HTTP calls.
 */
@Configuration
public class RestClientConfig {

    @Bean
    public RestClient restClient(RestClient.Builder builder, AppProperties appProperties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(appProperties.gemini().connectTimeoutSeconds()));
        requestFactory.setReadTimeout(Duration.ofSeconds(appProperties.gemini().readTimeoutSeconds()));
        return builder
                .requestFactory(requestFactory)
                .build();
    }
}
