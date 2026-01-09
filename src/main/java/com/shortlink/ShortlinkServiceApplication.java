package com.shortlink;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ShortlinkServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShortlinkServiceApplication.class, args);
    }
}

