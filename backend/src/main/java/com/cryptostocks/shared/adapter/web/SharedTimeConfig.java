package com.cryptostocks.shared.adapter.web;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SharedTimeConfig {

    @Bean
    public Clock utcClock() {
        return Clock.systemUTC();
    }
}
