package com.logitrack.config;

import com.logitrack.model.Role;
import com.logitrack.model.User;
import com.logitrack.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {
    @Bean
    CommandLineRunner createDefaultAccounts(UserRepository users, PasswordEncoder encoder, JdbcTemplate jdbcTemplate) {
        return args -> {
            jdbcTemplate.execute("ALTER TABLE users MODIFY COLUMN role VARCHAR(32) NOT NULL");
            jdbcTemplate.execute("ALTER TABLE shipments MODIFY COLUMN status VARCHAR(32) NOT NULL");
            jdbcTemplate.execute("ALTER TABLE tracking_history MODIFY COLUMN status VARCHAR(32) NOT NULL");
            if (!users.existsByEmail("admin@logitrack.com")) {
                users.save(new User("LogiTrack Admin","admin@logitrack.com",encoder.encode("Admin@123"),"0000000000",Role.ADMIN));
                System.out.println("Default LogiTrack admin created: admin@logitrack.com / Admin@123");
            }
            if (!users.existsByEmail("partner@logitrack.com")) {
                users.save(new User("LogiTrack Partner","partner@logitrack.com",encoder.encode("partner123"),"0000000001",Role.DELIVERY_AGENT));
                System.out.println("Default LogiTrack partner created: partner@logitrack.com / partner123");
            }
        };
    }
}
