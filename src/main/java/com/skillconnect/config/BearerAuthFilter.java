package com.skillconnect.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class BearerAuthFilter extends OncePerRequestFilter {
    private static final Pattern BEARER_PATTERN = Pattern.compile("^Bearer ([a-f0-9]{64})$");
    private final JdbcTemplate jdbc;

    public BearerAuthFilter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public static String sha256Hex(String token) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null) {
            Matcher m = BEARER_PATTERN.matcher(header);
            if (m.matches()) {
                String tokenHash = sha256Hex(m.group(1));
                List<AuthenticatedUser> users = jdbc.query(
                    """
                    SELECT a.id, a.full_name, a.email, a.phone, a.city, a.address, a.role, a.avatar, a.active
                    FROM accounts a
                    JOIN sessions s ON s.user_id = a.id
                    WHERE s.token_hash = ? AND s.expires_at > now() AND a.active = true
                    """,
                    (rs, rowNum) -> new AuthenticatedUser(
                        UUID.fromString(rs.getString("id")),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        rs.getString("phone"),
                        rs.getString("city"),
                        rs.getString("address"),
                        rs.getString("role"),
                        rs.getString("avatar") != null ? UUID.fromString(rs.getString("avatar")) : null,
                        rs.getBoolean("active"),
                        tokenHash
                    ),
                    tokenHash
                );
                if (!users.isEmpty()) {
                    AuthenticatedUser user = users.getFirst();
                    var auth = new UsernamePasswordAuthenticationToken(
                        user,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + user.role().toUpperCase()))
                    );
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
