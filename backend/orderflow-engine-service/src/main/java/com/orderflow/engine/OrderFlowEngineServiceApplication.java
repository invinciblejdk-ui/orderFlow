package com.orderflow.engine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class OrderFlowEngineServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderFlowEngineServiceApplication.class, args);
    }
}
