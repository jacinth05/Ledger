package in.ledger;

import static in.ledger.Errors.*;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
class AuthController {
  record Registration(
      @NotBlank @Size(max = 100) String name,
      @NotBlank @Email @Size(max = 254) String email,
      @NotBlank @Size(min = 8, max = 72) String password) {}

  record Login(
      @NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 72) String password) {}

  record Profile(Long id, String name, String email) {}

  record Tokens(String accessToken, Profile user) {}

  private final Accounts users;
  private final Sessions sessions;
  private final Categories categories;
  private final BCryptPasswordEncoder passwords;
  private final AuthenticationManager manager;
  private final JwtEncoder jwt;
  private final boolean secure;
  private final SecureRandom random = new SecureRandom();

  AuthController(
      Accounts u,
      Sessions s,
      Categories c,
      BCryptPasswordEncoder p,
      AuthenticationManager m,
      JwtEncoder j,
      @Value("${app.secure}") boolean secure) {
    users = u;
    sessions = s;
    categories = c;
    passwords = p;
    manager = m;
    jwt = j;
    this.secure = secure;
  }

  @GetMapping("/csrf")
  Map<String, String> csrf(CsrfToken t) {
    return Map.of("token", t.getToken(), "headerName", t.getHeaderName());
  }

  Profile profile(Account a) {
    return new Profile(a.id, a.name, a.email);
  }

  @GetMapping("/me")
  Profile me(Principal p) {
    return profile(users.findById(Long.valueOf(p.getName())).orElseThrow(Errors::missing));
  }

  void checkPassword(String password) {
    if (password.getBytes(StandardCharsets.UTF_8).length > 72)
      throw bad("Password exceeds 72 UTF-8 bytes");
  }

  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  @Transactional
  Profile register(@Valid @RequestBody Registration r) {
    checkPassword(r.password());
    Account a = new Account();
    a.name = r.name().strip();
    a.email = r.email().toLowerCase(Locale.ROOT);
    if (users.findByEmail(a.email).isPresent()) throw conflict("Email already registered");
    a.passwordHash = passwords.encode(r.password());
    users.save(a);
    for (String name :
        List.of(
            "Salary",
            "Other income",
            "Food",
            "Transport",
            "Bills",
            "Shopping",
            "Rent",
            "Health",
            "Leisure")) {
      Category c = new Category();
      c.userId = a.id;
      c.name = name;
      c.kind = Set.of("Salary", "Other income").contains(name) ? "INCOME" : "EXPENSE";
      categories.save(c);
    }
    return profile(a);
  }

  @PostMapping("/login")
  @Transactional
  Tokens login(@Valid @RequestBody Login data, HttpServletResponse res) {
    checkPassword(data.password());
    String email = data.email().toLowerCase(Locale.ROOT);
    manager.authenticate(
        UsernamePasswordAuthenticationToken.unauthenticated(email, data.password()));
    sessions.removeExpired(Instant.now().getEpochSecond());
    return issue(users.findByEmail(email).orElseThrow(), res);
  }

  private String hash(String token) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private void cookie(HttpServletResponse res, String token, long age) {
    res.addHeader(
        "Set-Cookie",
        ResponseCookie.from("ledger_refresh", token)
            .path("/api/auth")
            .secure(secure)
            .sameSite("Strict")
            .httpOnly(true)
            .maxAge(age)
            .build()
            .toString());
  }

  private Tokens issue(Account a, HttpServletResponse res) {
    Instant now = Instant.now();
    var claims =
        JwtClaimsSet.builder()
            .issuer("ledger")
            .subject(a.id.toString())
            .issuedAt(now)
            .expiresAt(now.plusSeconds(900))
            .claim("role", a.userRole)
            .id(UUID.randomUUID().toString())
            .build();
    String access =
        jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    SessionToken t = new SessionToken();
    t.userId = a.id;
    t.tokenHash = hash(raw);
    t.expiresAt = now.getEpochSecond() + 604800;
    sessions.save(t);
    cookie(res, raw, 604800);
    return new Tokens(access, profile(a));
  }

  @PostMapping("/refresh")
  @Transactional
  Tokens refresh(
      @CookieValue(name = "ledger_refresh", defaultValue = "") String raw,
      HttpServletResponse res) {
    var t =
        sessions
            .findByTokenHash(hash(raw))
            .filter(s -> s.expiresAt > Instant.now().getEpochSecond())
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in again"));
    sessions.delete(t);
    return issue(users.findById(t.userId).orElseThrow(), res);
  }

  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @Transactional
  void logout(
      @CookieValue(name = "ledger_refresh", defaultValue = "") String raw,
      HttpServletResponse res) {
    sessions.findByTokenHash(hash(raw)).ifPresent(sessions::delete);
    cookie(res, "", 0);
  }
}
