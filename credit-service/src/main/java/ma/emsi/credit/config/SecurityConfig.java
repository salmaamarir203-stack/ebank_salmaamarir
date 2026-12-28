package ma.emsi.credit.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/internal/**", "/error").permitAll()
                // MCP : accessible seulement depuis cette machine (chatbot)
                .requestMatchers("/mcp").access((authentication, context) -> {
                    String ip = context.getRequest().getRemoteAddr();
                    return new AuthorizationDecision("127.0.0.1".equals(ip)
                            || "0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip));
                })
                .requestMatchers("/api/telegram/**").hasRole("CLIENT")
                .requestMatchers(HttpMethod.POST, "/api/credits").hasRole("CLIENT")
                .requestMatchers("/api/credits/mine").hasRole("CLIENT")
                .requestMatchers(HttpMethod.GET, "/api/credits").hasRole("CONSEILLER")
                .requestMatchers(HttpMethod.PUT, "/api/credits/**").hasRole("CONSEILLER")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter())));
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