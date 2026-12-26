package com.atharva.frontline.security;

import com.atharva.frontline.filter.JwtFilter;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import static com.atharva.frontline.constants.EndPoints.SWAGGER1;
import static com.atharva.frontline.constants.EndPoints.SWAGGER2;
import static com.atharva.frontline.constants.EndPoints.SWAGGER3;

@Configuration
@RequiredArgsConstructor
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class SecurityConfig {
    private final JwtFilter jwtFilter;
    private final ApiSecurityErrors errors;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/auth/customer/login", "/auth/customer/register", "/auth/customer/refresh", "/auth/customer/logout",
                                "/auth/user/login", "/auth/user/register", "/auth/user/refresh", "/auth/user/logout").permitAll()
                        .requestMatchers(SWAGGER1, SWAGGER2, SWAGGER3, "/ws").permitAll()
                        .requestMatchers(HttpMethod.POST, "/invite", "/copilot/chat").hasAnyRole("AGENT", "MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/invite").hasAnyRole("AGENT", "MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/invite/{id}").hasAnyRole("AGENT", "MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/ticket/open-ticket", "/rating").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.GET, "/ticket/all").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.GET, "/ticket", "/ticket/history").hasAnyRole("CUSTOMER", "AGENT", "MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/ticket/status").hasAnyRole("CUSTOMER", "AGENT", "MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/ticket/queue").hasAnyRole("MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/rating").hasAnyRole("CUSTOMER", "MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/chat", "/chat/messages", "/attachments").hasAnyRole("CUSTOMER", "AGENT", "MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/chat/messages", "/attachments", "/attachments/{id}/download")
                                .hasAnyRole("CUSTOMER", "AGENT", "MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/ticket/set-priority").hasAnyRole("MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/user/agents").hasAnyRole("MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/user/staff").hasRole("SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/assign", "/assign/escalate").hasAnyRole("MANAGER", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET, "/assign/agent").hasAnyRole("AGENT", "MANAGER", "SUPER_ADMIN")
                        .anyRequest().denyAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, error) ->
                                errors.write(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized"))
                        .accessDeniedHandler((request, response, error) ->
                                errors.write(response, HttpServletResponse.SC_FORBIDDEN, "Forbidden")))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
