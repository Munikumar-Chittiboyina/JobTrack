package com.jobtrack.backend.config;

import com.jobtrack.backend.security.JwtAuthenticationFilter;
import com.jobtrack.backend.security.RestAccessDeniedHandler;
import com.jobtrack.backend.security.RestAuthenticationEntryPoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler
    ) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/register",
                                "/api/auth/login",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/reset-password/validate").permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/recruiter/auth/register",
                                "/api/recruiter/auth/login",
                                "/api/recruiter/auth/forgot-password",
                                "/api/recruiter/auth/reset-password"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/recruiter/auth/reset-password/validate").permitAll()
                        .requestMatchers("/api/applications/**").hasRole("STUDENT")
                        .requestMatchers("/api/student/profile/**").hasRole("STUDENT")
                        .requestMatchers("/api/student/resume/**").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/student/interviews/**").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/jobs/**").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.POST, "/api/jobs/*/apply").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/auth/me").hasRole("STUDENT")
                        .requestMatchers("/api/recruiter/jobs/**").hasRole("RECRUITER")
                        .requestMatchers("/api/recruiter/applicants/**").hasRole("RECRUITER")
                        .requestMatchers("/api/recruiter/interviews/**").hasRole("RECRUITER")
                        .requestMatchers(HttpMethod.GET, "/api/recruiter/analytics/**").hasRole("RECRUITER")
                        .requestMatchers(HttpMethod.GET, "/api/recruiter/auth/me").hasRole("RECRUITER")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }
}
