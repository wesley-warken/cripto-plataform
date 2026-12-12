package com.cryptostocks;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CryptoStocksApplication {

    public static void main(String[] args) {
        SpringApplication.run(CryptoStocksApplication.class, args);
    }
}
