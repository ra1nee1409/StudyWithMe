package com.studywithme.config;

import com.studywithme.security.CustomAccessDeniedHandler;
import com.studywithme.security.JwtAuthenticationEntryPoint;
import com.studywithme.security.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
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

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationEntryPoint unauthorizedHandler;
    private final CustomAccessDeniedHandler accessDeniedHandler;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final List<String> allowedOrigins;

    public SecurityConfig(JwtAuthenticationEntryPoint unauthorizedHandler,
                          CustomAccessDeniedHandler accessDeniedHandler,
                          JwtAuthenticationFilter jwtAuthenticationFilter,
                          @Value("${app.cors.allowed-origins:http://localhost:8080,http://127.0.0.1:8080}") List<String> allowedOrigins) {
        this.unauthorizedHandler = unauthorizedHandler;
        this.accessDeniedHandler = accessDeniedHandler;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.allowedOrigins = allowedOrigins;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(AbstractHttpConfigurer::disable)
            .exceptionHandling(exception -> exception
                .authenticationEntryPoint(unauthorizedHandler)
                .accessDeniedHandler(accessDeniedHandler)
            )
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(authorize -> authorize
                .requestMatchers("/uploads/cv/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/payment/payos_transfer_handler").permitAll()
                .requestMatchers(HttpMethod.GET, "/payment/payos-callback").permitAll()
                .requestMatchers(
                    "/",
                    "/index",
                    "/index.html",
                    "/auth",
                    "/login",
                    "/dang-nhap",
                    "/register",
                    "/dang-ky",
                    "/khoa-hoc",
                    "/khoa-hoc/**",
                    "/gia-su",
                    "/gia-su/**",
                    "/tro-thanh-giang-vien",
                    "/tro-thanh-giang-vien/**",
                    "/cart",
                    "/cart/**",
                    "/checkout",
                    "/checkout/**",
                    "/*.html",
                    "/css/**",
                    "/js/**",
                    "/images/**",
                    "/uploads/banners/**",
                    "/uploads/avatars/**",
                    "/uploads/courses/**",
                    "/favicon.ico",
                    "/api/public/**",
                    "/api/auth/**",
                    "/error"
                ).permitAll()
                .requestMatchers("/ws-chat/**").authenticated()
                .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").hasAuthority("ROLE_QUAN_TRI")
                .requestMatchers("/admin", "/admin/**", "/api/admin/**").hasAuthority("ROLE_QUAN_TRI")
                .requestMatchers("/tutor", "/tutor/**", "/api/giang-vien/**", "/api/tutor/**").hasAuthority("ROLE_GIANG_VIEN")
                .requestMatchers("/student", "/student/**", "/api/hoc-vien/**", "/api/student/**").authenticated()
                .anyRequest().authenticated()
            );

        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Accept"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
