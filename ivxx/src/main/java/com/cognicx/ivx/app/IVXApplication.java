package com.cognicx.ivx.app;


import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;


@SpringBootApplication
@EnableAutoConfiguration
@ComponentScan(basePackages = "com.cognicx.ivx")
@EnableScheduling
@EnableRetry
@EnableAsync
public class IVXApplication {
    public static void main(String[] args) {
        SpringApplication.run(IVXApplication.class, args);
    }
}