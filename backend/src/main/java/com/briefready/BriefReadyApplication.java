package com.briefready;

import com.briefready.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class BriefReadyApplication {

    public static void main(String[] args) {
        SpringApplication.run(BriefReadyApplication.class, args);
    }
}
