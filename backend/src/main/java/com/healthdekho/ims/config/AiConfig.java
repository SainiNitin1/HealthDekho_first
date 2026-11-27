package com.healthdekho.ims.config;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    /** Model calls run here so the request thread can give up after the configured timeout. */
    @Bean(destroyMethod = "close")
    public ExecutorService recommendationExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
