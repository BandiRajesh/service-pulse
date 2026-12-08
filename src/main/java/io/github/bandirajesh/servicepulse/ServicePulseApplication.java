package io.github.bandirajesh.servicepulse;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class ServicePulseApplication {
    public static void main(String[] args) { SpringApplication.run(ServicePulseApplication.class, args); }
    @Bean Clock clock() { return Clock.systemUTC(); }
}
