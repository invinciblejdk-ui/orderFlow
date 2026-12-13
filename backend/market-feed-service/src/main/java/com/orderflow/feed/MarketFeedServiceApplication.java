package com.orderflow.feed;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class MarketFeedServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MarketFeedServiceApplication.class, args);
    }
}
