package com.studywithme.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
public class JwtTokenProvider {

    private static final Logger logger = LoggerFactory.getLogger(JwtTokenProvider.class);

    private final SecretKey key;
    private final long jwtExpirationInMs;
    // shortcut: in-memory token blacklist clears on restart; upgrade to Redis if running multiple backend instances
    private final ConcurrentHashMap<String, Long> revokedTokens = new ConcurrentHashMap<>();

    public JwtTokenProvider(
            @Value("${app.jwt.secret}") String jwtSecret,
            @Value("${app.jwt.expiration-ms:86400000}") long jwtExpirationInMs) {
        if (jwtSecret == null || jwtSecret.isBlank() || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret phải được cấu hình với độ dài tối thiểu 32 byte.");
        }
        if (jwtSecret.startsWith("dev_only_fallback")) {
            logger.warn("Đang sử dụng JWT_SECRET mặc định cho môi trường phát triển. Hãy đặt JWT_SECRET thật trong .env khi triển khai!");
        }
        this.key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        this.jwtExpirationInMs = jwtExpirationInMs;
    }

    public String generateToken(Authentication authentication) {
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        return generateTokenFromUserPrincipal(userPrincipal);
    }

    public String generateTokenFromUserPrincipal(UserPrincipal userPrincipal) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpirationInMs);

        List<String> roles = userPrincipal.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());

        return Jwts.builder()
                .subject(Long.toString(userPrincipal.getId()))
                .claim("email", userPrincipal.getEmail())
                .claim("hoTen", userPrincipal.getHoTen())
                .claim("roles", roles)
                .claim("pfp", passwordFingerprint(userPrincipal.getPassword()))
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(key)
                .compact();
    }

    public org.springframework.http.ResponseCookie buildAuthCookie(String token, boolean secure) {
        return org.springframework.http.ResponseCookie.from("studywithme_token", token)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Lax")
                .path("/")
                .maxAge(java.time.Duration.ofMillis(jwtExpirationInMs))
                .build();
    }

    public boolean matchesPasswordFingerprint(String token, String currentPasswordHash) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String tokenPfp = claims.get("pfp", String.class);
            if (tokenPfp == null) {
                return true;
            }
            return tokenPfp.equals(passwordFingerprint(currentPasswordHash));
        } catch (Exception ex) {
            return false;
        }
    }

    public void revokeToken(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            long expMs = claims.getExpiration() != null
                    ? claims.getExpiration().getTime()
                    : System.currentTimeMillis() + jwtExpirationInMs;
            if (revokedTokens.size() > 5000) {
                long now = System.currentTimeMillis();
                revokedTokens.entrySet().removeIf(e -> e.getValue() < now);
            }
            revokedTokens.put(sha256Hex(token), expMs);
        } catch (Exception ignored) {
            // Token đã hết hạn hoặc không hợp lệ sẵn
        }
    }

    public boolean isRevoked(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        Long expMs = revokedTokens.get(sha256Hex(token));
        if (expMs == null) {
            return false;
        }
        if (expMs < System.currentTimeMillis()) {
            revokedTokens.remove(sha256Hex(token));
            return false;
        }
        return true;
    }

    private static String passwordFingerprint(String passwordHash) {
        if (passwordHash == null || passwordHash.isEmpty()) {
            return "";
        }
        return sha256Hex(passwordHash).substring(0, 16);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 không khả dụng", e);
        }
    }

    public Long getUserIdFromJWT(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        return Long.parseLong(claims.getSubject());
    }

    public String getEmailFromJWT(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        return claims.get("email", String.class);
    }

    public boolean validateToken(String authToken) {
        if (isRevoked(authToken)) {
            return false;
        }
        try {
            Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(authToken);
            return true;
        } catch (io.jsonwebtoken.security.SecurityException | MalformedJwtException ex) {
            logger.error("Token JWT không hợp lệ: {}", ex.getMessage());
        } catch (ExpiredJwtException ex) {
            logger.error("Token JWT đã hết hạn: {}", ex.getMessage());
        } catch (UnsupportedJwtException ex) {
            logger.error("Token JWT không được hỗ trợ: {}", ex.getMessage());
        } catch (IllegalArgumentException ex) {
            logger.error("Chuỗi JWT claims rỗng: {}", ex.getMessage());
        }
        return false;
    }
}
