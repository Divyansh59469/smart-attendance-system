package com.smartworkforce;

import com.smartworkforce.Models.AppUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    record Login(@NotBlank String username, @NotBlank String password) {}

    private final Repos.Users users;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;

    AuthController(Repos.Users users, PasswordEncoder passwords, JwtEncoder jwt) {
        this.users = users;
        this.passwords = passwords;
        this.jwt = jwt;
    }

    @PostMapping("/login")
    Map<String, String> login(@Valid @RequestBody Login request) {
        AppUser user = users.findByUsername(request.username())
            .filter(u -> u.employee == null || u.employee.active)
            .filter(u -> passwords.matches(request.password(), u.passwordHash))
            .orElseThrow(() -> Support.error(HttpStatus.UNAUTHORIZED, "Wrong username or password"));

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .subject(user.username)
            .issuedAt(now)
            .expiresAt(now.plus(Duration.ofHours(8)))
            .build();
        String token = jwt.encode(JwtEncoderParameters.from(
            JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return Map.of("token", token, "role", user.role.name());
    }
}
