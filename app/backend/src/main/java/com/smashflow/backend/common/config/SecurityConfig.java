
package com.smashflow.backend.common.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.smashflow.backend.modules.identity.security.filter.JwtAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

        @Value("${app.cors.allowed-origin:http://localhost:5173}")
        private String allowedFrontendOrigin;
        private final JwtAuthenticationFilter jwtAuthenticationFilter;

        public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
                this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        }

        @Bean
        public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
        }

        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http)
                        throws Exception {
                http
                                .cors(Customizer.withDefaults())
                                .csrf(AbstractHttpConfigurer::disable)
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                .authorizeHttpRequests(auth -> auth
                                                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                                                .requestMatchers(HttpMethod.GET, "/api/v1/reports")
                                                .hasRole("MANAGER")
                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/v1/auth/change-password")
                                                .authenticated()
                                                .requestMatchers(
                                                                "/api/v1/auth/**",

                                                                "/error")
                                                .permitAll()
                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/v1/courts",
                                                                "/api/v1/courts/id",
                                                                "/api/v1/courts/*/availability")
                                                .permitAll()
                                                .requestMatchers(
                                                                "/api/v1/price-configs/**",
                                                                "/api/v1/business-hour-configs/**",
                                                                "/api/admin/discount_configs/**",
                                                                "/api/admin/staffs/**",
                                                                "/api/admin/customers/**")
                                                .hasRole("MANAGER")
                                                .requestMatchers(HttpMethod.POST, "/api/recurring-bookings/preview")
                                                .access(org.springframework.security.authorization.AuthorizationManagers.anyOf(
                                                        org.springframework.security.authorization.AuthenticatedAuthorizationManager.anonymous(),
                                                        org.springframework.security.authorization.AuthorityAuthorizationManager.hasRole("CUSTOMER")))
                                                .requestMatchers("/api/v1/staff/**")
                                                .hasAnyRole("STAFF", "MANAGER")
                                                .requestMatchers(
                                                                "/api/v1/bookings/**",
                                                                "/api/recurring-bookings/**")
                                                .hasRole("CUSTOMER")
                                                .requestMatchers(HttpMethod.POST, "/api/v1/chatbot/chat")
                                                .access(org.springframework.security.authorization.AuthorizationManagers.anyOf(
                                                        org.springframework.security.authorization.AuthenticatedAuthorizationManager.anonymous(),
                                                        org.springframework.security.authorization.AuthorityAuthorizationManager.hasRole("CUSTOMER")))
                                                .requestMatchers(HttpMethod.GET, "/api/v1/chatbot/support")
                                                .access(org.springframework.security.authorization.AuthorizationManagers.anyOf(
                                                        org.springframework.security.authorization.AuthenticatedAuthorizationManager.anonymous(),
                                                        org.springframework.security.authorization.AuthorityAuthorizationManager.hasRole("CUSTOMER")))
                                                .requestMatchers("/api/v1/chatbot/**")
                                                .hasRole("CUSTOMER")
                                                .requestMatchers(HttpMethod.POST, "/api/v1/services")
                                                .hasRole("MANAGER")
                                                .requestMatchers(HttpMethod.PUT, "/api/v1/services/*")
                                                .hasRole("MANAGER")
                                                .requestMatchers(HttpMethod.PATCH, "/api/v1/services/*/status")
                                                .hasRole("MANAGER")
                                                .requestMatchers(HttpMethod.DELETE, "/api/v1/services/*")
                                                .hasRole("MANAGER")
                                                .requestMatchers(HttpMethod.POST, "/api/v1/courts")
                                                .hasRole("MANAGER")
                                                .requestMatchers(HttpMethod.PATCH, "/api/v1/courts/**")
                                                .hasRole("MANAGER")
                                                .requestMatchers(
                                                                "/api/v1/admin/faqs",
                                                                "/api/v1/admin/faqs/**")
                                                .hasRole("MANAGER")
                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/v1/courts/*/image")
                                                .hasRole("MANAGER")
                                                .requestMatchers(
                                                                HttpMethod.DELETE,
                                                                "/api/v1/courts/*/image")
                                                .hasRole("MANAGER")
                                                .anyRequest().authenticated())
                                .exceptionHandling(ex -> ex.authenticationEntryPoint(
                                                (req, res, e) -> {
                                                        res.setStatus(401);
                                                        res.setContentType("application/json;charset=UTF-8");
                                                        res.getWriter().write(
                                                                        "{\"message\":\"Chưa đăng nhập hoặc token không hợp lệ\"}");
                                                }))
                                .addFilterBefore(
                                                jwtAuthenticationFilter,
                                                UsernamePasswordAuthenticationFilter.class);

                return http.build();
        }

        @Bean
        public CorsConfigurationSource corsConfigurationSource() {
                CorsConfiguration config = new CorsConfiguration();
                config.setAllowedOrigins(List.of(allowedFrontendOrigin));
                config.setAllowedMethods(
                                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
                config.setAllowedHeaders(List.of("*"));
                config.setAllowCredentials(true);

                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/**", config);

                return source;
        }
}
