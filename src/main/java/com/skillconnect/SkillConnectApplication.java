package com.skillconnect;

import com.skillconnect.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
@EnableScheduling
public class SkillConnectApplication {

    public static void main(String[] args) {
        SpringApplication.run(SkillConnectApplication.class, args);
    }
}
