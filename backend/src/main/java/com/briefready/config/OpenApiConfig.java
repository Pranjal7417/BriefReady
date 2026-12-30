package com.briefready.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger metadata configuration.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI briefReadyOpenApi(AppProperties appProperties) {
        return new OpenAPI()
                .info(new Info()
                        .title(appProperties.name() + " API")
                        .version(appProperties.version())
                        .description("Evidence-grounded project brief analysis API"));
    }
}
