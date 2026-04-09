package com.chilis.survey.filler;

import org.springframework.boot.SpringApplication;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FillerApplication {

    public static void main(String[] args) {
        SpringApplication.run(FillerApplication.class, args);
    }

}
