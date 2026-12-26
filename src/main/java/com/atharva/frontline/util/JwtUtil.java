package com.atharva.frontline.util;

import com.atharva.frontline.security.AccountType;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Component
public class JwtUtil {
    private static final String ISSUER = "Frontline";
    private final long accessExpiration;
    private final SecretKey key;
    private final JwtParser parser;

    public JwtUtil(@Value("${jwt.accessExpiration}") long accessExpiration, @Value("${jwt.secret}") String secret) {
        this.accessExpiration = accessExpiration;
        key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        parser = Jwts.parserBuilder().requireIssuer(ISSUER).setSigningKey(key).build();
    }

    public Claims extractClaims(String token) {
        return parser.parseClaimsJws(token).getBody();
    }

    public String generateJwtToken(String username, AccountType type) {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(username)
                .setIssuer(ISSUER)
                .setIssuedAt(Date.from(now))
                .claim("role-type", type.name())
                .setExpiration(Date.from(now.plusMillis(accessExpiration)))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }
}
