package com.examplebank.bankguard.security;

import com.examplebank.bankguard.api.Errors;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.*;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
public class SecurityConfig {
    private void common(HttpSecurity http, ObjectMapper json) throws Exception {
        http.csrf(c -> c.disable()).requestCache(c -> c.disable())
                .headers(headers -> headers
                    .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                    .referrerPolicy(referrer -> referrer.policy(
                            org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                    .permissionsPolicyHeader(permissions -> permissions.policy("camera=(), microphone=(), geolocation=()")))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                    .authenticationEntryPoint((q,r,x) -> Errors.write(json,q,r,401,"UNAUTHENTICATED"))
                    .accessDeniedHandler((q,r,x) -> Errors.write(json,q,r,403,"FORBIDDEN")));
    }

    @Bean @Order(1)
    SecurityFilterChain service(HttpSecurity http, Environment env, ObjectMapper json) throws Exception {
        common(http, json);
        byte[] key = DemoIdentity.required(env, "BANKGUARD_API_KEY").getBytes(StandardCharsets.UTF_8);
        if (key.length < 32) throw new IllegalStateException("API key requires at least 32 bytes");
        http.securityMatcher("/v1/screen/**")
            .authorizeHttpRequests(a -> a.requestMatchers(HttpMethod.POST, "/v1/screen/input",
                    "/v1/screen/output").hasRole("SERVICE").anyRequest().denyAll())
            .addFilterBefore(new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest q, HttpServletResponse r, FilterChain chain)
                        throws IOException, ServletException {
                    String supplied = q.getHeader("X-API-Key");
                    if (supplied != null && MessageDigest.isEqual(key, supplied.getBytes(StandardCharsets.UTF_8))) {
                        SecurityContextHolder.getContext().setAuthentication(
                            UsernamePasswordAuthenticationToken.authenticated("service", null,
                                List.of(new SimpleGrantedAuthority("ROLE_SERVICE"))));
                    }
                    chain.doFilter(q, r);
                }
            }, AnonymousAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    SecurityFilterChain human(HttpSecurity http, ObjectMapper json) throws Exception {
        common(http, json);
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String role = jwt.getClaimAsString("role");
            return ("ADMIN".equals(role) || "ANALYST".equals(role))
                    ? List.of(new SimpleGrantedAuthority("ROLE_" + role)) : List.of();
        });
        http.authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                .requestMatchers(HttpMethod.GET, "/actuator/health", "/health").permitAll()
                .requestMatchers(HttpMethod.POST, "/v1/audit/*/override").hasRole("ANALYST")
                .requestMatchers(HttpMethod.POST, "/v1/chat/proxy").hasAnyRole("ADMIN","ANALYST")
                .requestMatchers(HttpMethod.GET, "/v1/audit", "/v1/audit/verify", "/v1/stats", "/v1/stats/dashboard", "/v1/policies")
                    .hasAnyRole("ADMIN","ANALYST")
                .anyRequest().denyAll())
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter))
                .authenticationEntryPoint((q,r,x) -> Errors.write(json,q,r,401,"UNAUTHENTICATED")));
        return http.build();
    }
}
