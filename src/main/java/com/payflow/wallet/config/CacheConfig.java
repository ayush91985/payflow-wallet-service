package com.payflow.wallet.config;

import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CacheConfig {
    @Bean
    RedisCacheManagerBuilderCustomizer transactionAwareCache() {
        // Evict only after a successful DB commit, not before commit/rollback.
        return builder -> builder.transactionAware();
    }
}
