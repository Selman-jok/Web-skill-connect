package com.skillconnect.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillconnect.common.GlobalExceptionHandler.ErrorDetail;
import com.skillconnect.common.GlobalExceptionHandler.ErrorEnvelope;
import com.skillconnect.common.RequestCorrelationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.util.UUID;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final BearerAuthFilter bearerAuthFilter;
    private final ObjectMapper objectMapper;

    public SecurityConfig(BearerAuthFilter bearerAuthFilter, ObjectMapper objectMapper) {
        this.bearerAuthFilter = bearerAuthFilter;
        this.objectMapper = objectMapper;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/health").permitAll()
                .requestMatchers("/ws/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login",
                    "/api/v1/auth/forgot-password", "/api/v1/auth/reset-password").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/auth/demo-config").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/categories", "/api/v1/workers", "/api/v1/workers/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/workers/nearby").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/media/**").permitAll()
                .requestMatchers("/api/v1/**").authenticated()
                .anyRequest().permitAll()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) -> writeError(req, res, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Sign in to continue."))
                .accessDeniedHandler((req, res, e) -> writeError(req, res, HttpStatus.FORBIDDEN, "FORBIDDEN", "Your role cannot perform this action."))
            )
            .addFilterBefore(bearerAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private void writeError(HttpServletRequest req, HttpServletResponse res, HttpStatus status, String code, String message) throws IOException {
        Object rid = req.getAttribute(RequestCorrelationFilter.REQUEST_ID_ATTR);
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(res.getOutputStream(),
            new ErrorEnvelope(new ErrorDetail(code, message, null), rid != null ? rid.toString() : UUID.randomUUID().toString()));
    }
}
