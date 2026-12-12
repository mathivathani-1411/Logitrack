package com.logitrack.config;

import com.logitrack.security.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.*;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;

import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    private final JwtAuthFilter jwtFilter;
    private final UserDetailsService userDetailsService;
    @Value("${app.cors.allowed-origins}") private List<String> allowedOrigins;
    public SecurityConfig(JwtAuthFilter jwtFilter, UserDetailsService userDetailsService) {
        this.jwtFilter = jwtFilter; this.userDetailsService = userDetailsService;
    }
    @Bean public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }
    @Bean public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
    @Bean public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET","POST","PUT","DELETE","OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization","Content-Type"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
    @Bean public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .cors(cors -> {})
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authenticationProvider(authenticationProvider())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**", "/api/tracking/**").permitAll()
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/api/admin/**", "/api/dashboard/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/shipments/assigned").hasRole("DELIVERY_AGENT")
                .requestMatchers(HttpMethod.POST, "/api/shipments").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/shipments/*/assign/*").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/shipments/*/status").hasAnyRole("ADMIN", "AGENT", "DELIVERY_AGENT")
                .requestMatchers(HttpMethod.POST, "/api/shipments/*/delivery-proof").hasAnyRole("AGENT", "DELIVERY_AGENT")
                .requestMatchers(HttpMethod.GET, "/api/shipments/*/delivery-proof", "/api/shipments/*/delivery-proof/**")
                    .hasAnyRole("ADMIN", "AGENT", "DELIVERY_AGENT")
                .requestMatchers(HttpMethod.GET, "/api/shipments/*/activity").hasAnyRole("ADMIN", "AGENT", "DELIVERY_AGENT")
                .requestMatchers(HttpMethod.PUT, "/api/shipments/*").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/shipments/*").hasRole("ADMIN")
                .requestMatchers("/api/partner/**").hasAnyRole("AGENT", "DELIVERY_AGENT")
                .anyRequest().authenticated())
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
