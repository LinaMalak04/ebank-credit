package ma.enset.credit.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
    @Bean
    SecurityFilterChain securite(HttpSecurity http) throws Exception {
        var convertisseur = new JwtAuthenticationConverter();
        convertisseur.setJwtGrantedAuthoritiesConverter(new RolesKeycloak());
        return http
                // Pas de session ni de cookie : l'identité vient uniquement du jeton
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/telegram/code").hasRole("CLIENT")
                        .requestMatchers("/api/telegram/**").hasRole("BOT")
                        .requestMatchers(HttpMethod.POST, "/api/credits").hasRole("CLIENT")
                        .requestMatchers(HttpMethod.GET, "/api/credits/mes-demandes").hasRole("CLIENT")
                        .requestMatchers(HttpMethod.GET, "/api/credits", "/api/credits/stats").hasRole("CONSEILLER")
                        .requestMatchers(HttpMethod.PUT, "/api/credits/*/decision").hasRole("CONSEILLER")
                        // Le contrôleur vérifie en plus que la demande appartient au client
                        .requestMatchers(HttpMethod.GET, "/api/credits/*").hasAnyRole("CLIENT", "CONSEILLER")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(convertisseur)))
                .build();
    }
}
