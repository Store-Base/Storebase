package com.storebase;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class StoreBaseApplication {
    public static void main(String[] args) {
        SpringApplication.run(StoreBaseApplication.class, args);
    }
}
