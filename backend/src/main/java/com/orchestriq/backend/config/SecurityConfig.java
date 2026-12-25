
package com.orchestriq.backend.config;

import com.orchestriq.backend.security.JwtAuthenticationFilter;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpMethod;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter) {

        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            CorsConfigurationSource corsConfigurationSource) throws Exception {

        http
                .csrf(csrf -> csrf.disable())

                .cors(cors -> cors.configurationSource(corsConfigurationSource))

                .formLogin(form -> form.disable())

                .httpBasic(basic -> basic.disable())

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                .exceptionHandling(exceptions -> exceptions

                        .authenticationEntryPoint((request, response, exception) ->
                                response.sendError(
                                        jakarta.servlet.http.HttpServletResponse.SC_UNAUTHORIZED,
                                        "Unauthorized"
                                )
                        )

                        .accessDeniedHandler((request, response, exception) ->
                                response.sendError(
                                        jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN,
                                        "Forbidden"
                                )
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        // Public login
                        .requestMatchers("/api/v1/auth/login")
                        .permitAll()

                        .requestMatchers("/api/v1/auth/**")
                        .authenticated()

                        // User Management - District Admin only
                        // User creation - District Admin and Hospital Admin
                        .requestMatchers(
                                HttpMethod.POST,
                                 "/api/v1/users"
                                ).hasAnyRole("DISTRICT_ADMIN", "HOSPITAL_ADMIN")

                        // Hospital Admin - read users from their own facility
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/users/my-facility"
                        )
                        .hasRole("HOSPITAL_ADMIN")

                        // All other User Management operations - District Admin only
                        .requestMatchers(
                                "/api/v1/users",
                                        "/api/v1/users/**",
                                        "/api/v1/facilities/*/users"
                                ).hasRole("DISTRICT_ADMIN")

                        // Designation creation
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/designations"
                        )
                        .hasRole("DISTRICT_ADMIN")

                        // Designation update
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/v1/designations/**"
                        )
                        .hasRole("DISTRICT_ADMIN")

                        // Designation status
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/v1/designations/**"
                        )
                        .hasRole("DISTRICT_ADMIN")

                        // Everything else requires authentication
                        .anyRequest().authenticated()
                )

                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origin:http://localhost:5173}")
            String allowedOrigin) {

        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(List.of(allowedOrigin));

        configuration.setAllowedMethods(List.of(
                "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"
        ));

        configuration.setAllowedHeaders(List.of(
                "Authorization", "Content-Type", "Accept"
        ));

        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}
