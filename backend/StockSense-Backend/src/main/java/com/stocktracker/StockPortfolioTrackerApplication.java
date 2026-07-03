package com.stocktracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * App entry point.
 *
 * Spring Boot will:
 * - start an embedded web server (Tomcat by default)
 * - auto-configure components based on dependencies on the classpath
 * - scan `com.stocktracker` and sub-packages for controllers/services/etc.
 */
@SpringBootApplication
@EnableJpaRepositories(basePackages = "com.stocktracker.repository")
@EnableScheduling
public class StockPortfolioTrackerApplication {

    public static void main(String[] args) {
        SpringApplication.run(StockPortfolioTrackerApplication.class, args);
    }
}