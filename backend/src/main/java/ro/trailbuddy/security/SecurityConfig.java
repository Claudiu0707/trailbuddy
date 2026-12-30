package ro.trailbuddy.security;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import ro.trailbuddy.config.AppProperties;

import java.util.List;

@Configuration
@EnableMethodSecurity
class SecurityConfig {

    @Bean
    SecurityFilterChain api(HttpSecurity http, JwtService jwt, UserAuthenticationConverter converter,
                            AccountStatusFilter accountStatus, ProblemWriter problems, AppProperties properties)
            throws Exception {
        AuthenticationEntryPoint unauthenticated = (request, response, e) ->
                problems.write(response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Please sign in");
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.corsOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        UrlBasedCorsConfigurationSource corsSource = new UrlBasedCorsConfigurationSource();
        corsSource.registerCorsConfiguration("/**", cors);

        return http
                // Bearer tokens only, never cookies, so there is no ambient credential for CSRF to abuse.
                .csrf(c -> c.disable())
                .cors(c -> c.configurationSource(corsSource))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMINISTRATOR")
                        .requestMatchers("/api/v1/moderation/**").hasAnyRole("MODERATOR", "ADMINISTRATOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/feed", "/api/v1/posts/**", "/api/v1/regions/**",
                                "/api/v1/trails/**", "/api/v1/safety/**", "/api/v1/weather/**", "/api/v1/guides/**",
                                "/uploads/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.decoder(jwt::decode).jwtAuthenticationConverter(converter))
                        .authenticationEntryPoint(unauthenticated))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler((request, response, x) -> problems.write(response, HttpStatus.FORBIDDEN,
                                "FORBIDDEN", "You do not have permission to do this")))
                .addFilterBefore(accountStatus, AuthorizationFilter.class)
                .build();
    }

    /** The filter belongs to the security chain only; stop Boot from also registering it globally. */
    @Bean
    FilterRegistrationBean<AccountStatusFilter> accountStatusRegistration(AccountStatusFilter filter) {
        FilterRegistrationBean<AccountStatusFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
