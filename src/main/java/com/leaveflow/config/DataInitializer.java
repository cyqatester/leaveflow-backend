package com.leaveflow.config;

import com.leaveflow.service.DataSeeder;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {
    @Bean
    ApplicationRunner seedLeaveFlow(DataSeeder dataSeeder) {
        return args -> dataSeeder.seed();
    }
}
