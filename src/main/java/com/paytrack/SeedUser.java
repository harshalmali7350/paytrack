package com.paytrack;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Configuration
public class SeedUser {

    @Bean
    CommandLineRunner seedPasswordHash() {
        return args -> {
            String password = "ChangeMe123!";
            String hash = new BCryptPasswordEncoder().encode(password);
            System.out.println("BCrypt password hash: " + hash);
        };
    }
}
