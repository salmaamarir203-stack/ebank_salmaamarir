package com.ma.gatewayservice;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain security(ServerHttpSecurity http) {
        http.csrf(ServerHttpSecurity.CsrfSpec::disable)
            .authorizeExchange(auth -> auth
                .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // Les roles precis sont verifies par ces services
                .pathMatchers("/CREDIT/api/**", "/RELEVES/api/**").authenticated()
                .pathMatchers("/ANALYTICS-SERVICE/api/**",
                        "/EBANK-SERVICE/accounts/**", "/EBANK-SERVICE/operations/**",
                        "/CUSTOMER-SERVICE/customers/**", "/EBANK-BOT/**").hasRole("CONSEILLER")
                // Tout le reste (/internal, /mcp, ...) est ferme
                .anyExchange().denyAll())
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(
                    new ReactiveJwtAuthenticationConverterAdapter(converter()))));
        return http.build();
    }

    @SuppressWarnings("unchecked")
    private JwtAuthenticationConverter converter() {
        JwtAuthenticationConverter c = new JwtAuthenticationConverter();
        c.setJwtGrantedAuthoritiesConverter(jwt -> {
            Map<String, Object> realm = jwt.getClaim("realm_access");
            Collection<String> roles = realm == null
                    ? List.of()
                    : (Collection<String>) realm.getOrDefault("roles", List.of());
            return roles.stream()
                    .map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r))
                    .toList();
        });
        return c;
    }
}
