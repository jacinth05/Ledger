package in.ledger;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.*;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.*;

@Configuration
class SecurityConfig {
  @Bean
  BCryptPasswordEncoder encoder() {
    return new BCryptPasswordEncoder(12);
  }

  @Bean
  AuthenticationManager manager(Accounts users, BCryptPasswordEncoder encoder) {
    UserDetailsService lookup =
        email -> {
          Account a =
              users.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("Unknown"));
          return User.withUsername(a.email).password(a.passwordHash).roles(a.userRole).build();
        };
    var provider = new DaoAuthenticationProvider(lookup);
    provider.setPasswordEncoder(encoder);
    return new ProviderManager(provider);
  }

  @Bean
  SecretKey secret(
      @Value("${app.secret}") String encoded, org.springframework.core.env.Environment env) {
    byte[] key;
    if (encoded.isBlank() && !env.matchesProfiles("prod", "mysql")) {
      key = new byte[32];
      new SecureRandom().nextBytes(key);
    } else key = Base64.getDecoder().decode(encoded);
    if (key.length < 32)
      throw new IllegalArgumentException("Set JWT_SECRET to a Base64 key of at least 32 bytes");
    return new SecretKeySpec(key, "HmacSHA256");
  }

  @Bean
  JwtEncoder jwtEncoder(SecretKey key) {
    return new NimbusJwtEncoder(new ImmutableSecret<>(key));
  }

  @Bean
  JwtDecoder decoder(SecretKey key) {
    var d = NimbusJwtDecoder.withSecretKey(key).build();
    d.setJwtValidator(JwtValidators.createDefaultWithIssuer("ledger"));
    return d;
  }

  @Bean
  SecurityFilterChain filter(HttpSecurity http, @Value("${app.secure}") boolean secure)
      throws Exception {
    var cookies = new CookieCsrfTokenRepository();
    cookies.setCookieCustomizer(c -> c.secure(secure).sameSite("Strict").path("/"));
    var roles = new JwtGrantedAuthoritiesConverter();
    roles.setAuthoritiesClaimName("role");
    roles.setAuthorityPrefix("ROLE_");
    var converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(roles);
    return http.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .csrf(
            c ->
                c.csrfTokenRepository(cookies)
                    .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                    .ignoringRequestMatchers(
                        "/api/transactions",
                        "/api/transactions/**",
                        "/api/categories",
                        "/api/categories/**",
                        "/api/budgets/**"))
        .authorizeHttpRequests(
            a ->
                a.requestMatchers(
                        "/api/auth/login",
                        "/api/auth/register",
                        "/api/auth/refresh",
                        "/api/auth/logout",
                        "/api/auth/csrf")
                    .permitAll()
                    .requestMatchers("/api/**")
                    .hasRole("USER")
                    .anyRequest()
                    .permitAll())
        .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter)))
        .logout(l -> l.disable())
        .build();
  }
}
