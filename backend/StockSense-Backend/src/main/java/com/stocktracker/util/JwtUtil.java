package com.stocktracker.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtUtil {

    private final Key signingKey;
    private final long expirationMs;

    public JwtUtil(@Value("${jwt.secret:dev-secret}") String secret,
                   @Value("${jwt.expiration:86400000}") long expirationMs) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    public String generateToken(String username) {
        Date now = new Date();
        Date exp = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(exp)
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public boolean validateToken(String token) {
        try {
            extractAllClaims(token);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    public String extractUsername(String token) {
        Claims claims = extractAllClaims(token);
        return claims == null ? null : claims.getSubject();
    }

    private Claims extractAllClaims(String token) {
        try {
            // Try parserBuilder() -> build() -> parseClaimsJws
            try {
                // Use reflection to support multiple jjwt versions at runtime
                java.lang.reflect.Method parserBuilder = Jwts.class.getMethod("parserBuilder");
                Object builder = parserBuilder.invoke(null);
                java.lang.reflect.Method setKey = builder.getClass().getMethod("setSigningKey", Object.class);
                Object withKey = setKey.invoke(builder, signingKey);
                java.lang.reflect.Method build = withKey.getClass().getMethod("build");
                Object parser = build.invoke(withKey);
                java.lang.reflect.Method parse = parser.getClass().getMethod("parseClaimsJws", String.class);
                Object jws = parse.invoke(parser, token);
                java.lang.reflect.Method getBody = jws.getClass().getMethod("getBody");
                Object body = getBody.invoke(jws);
                return (Claims) body;
            } catch (NoSuchMethodException e) {
                // Fallback to older API: Jwts.parser().setSigningKey(...).parseClaimsJws(token).getBody();
                java.lang.reflect.Method parserMethod = Jwts.class.getMethod("parser");
                Object parser = parserMethod.invoke(null);
                java.lang.reflect.Method setKey = parser.getClass().getMethod("setSigningKey", Object.class);
                Object parserWithKey = setKey.invoke(parser, signingKey);
                java.lang.reflect.Method parse = parserWithKey.getClass().getMethod("parseClaimsJws", String.class);
                Object jws = parse.invoke(parserWithKey, token);
                java.lang.reflect.Method getBody = jws.getClass().getMethod("getBody");
                Object body = getBody.invoke(jws);
                return (Claims) body;
            }
        } catch (Exception ex) {
            throw new RuntimeException("Failed to parse JWT token", ex);
        }
    }
}

