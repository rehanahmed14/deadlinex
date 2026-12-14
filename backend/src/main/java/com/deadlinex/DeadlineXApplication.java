package com.deadlinex;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DeadlineXApplication {

    public static void main(String[] args) {
        SpringApplication.run(DeadlineXApplication.class, args);
    }
}
