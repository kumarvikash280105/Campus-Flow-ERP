package com.campusflow.erp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CampusFlowErpApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusFlowErpApplication.class, args);
    }
}
