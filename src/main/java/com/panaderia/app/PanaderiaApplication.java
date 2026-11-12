package com.panaderia.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication(scanBasePackages = "com.panaderia")
@EntityScan(basePackages = "com.panaderia.domain")
@EnableJpaRepositories(basePackages = "com.panaderia.repository")
public class PanaderiaApplication {
    public static void main(String[] args) {
        SpringApplication.run(PanaderiaApplication.class, args);
    }
}

