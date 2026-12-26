package com.payflow.wallet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class PayflowWalletApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayflowWalletApplication.class, args);
    }
}
