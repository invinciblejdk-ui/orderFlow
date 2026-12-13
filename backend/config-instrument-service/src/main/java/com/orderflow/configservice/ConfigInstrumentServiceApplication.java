package com.orderflow.configservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class ConfigInstrumentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConfigInstrumentServiceApplication.class, args);
    }
}
