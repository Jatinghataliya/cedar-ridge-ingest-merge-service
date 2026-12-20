package com.cedarridge.tenant.security;

import com.cedarridge.tenant.entity.Tenant;
import com.cedarridge.tenant.repository.TenantRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;

@Component
public class TenantFilter extends OncePerRequestFilter {
    private static final String LOCAL_SEED_KEY_HASH =
        "3700285e3c8496a57e45eb1ccd43f2424852788576961320fbb31f86f17edb61";
    private final TenantRepository tenants;
    private final String devKey;
    private final Environment environment;

    public TenantFilter(TenantRepository tenants,
                        @Value("${cedarridge.dev-tenant-api-key:dev-local-key}") String devKey,
                        Environment environment) {
        this.tenants = tenants;
        this.devKey = devKey;
        this.environment = environment;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.startsWith("/actuator/") || path.equals("/swagger-ui.html")
            || path.startsWith("/swagger-ui/") || path.equals("/v3/api-docs")
            || path.startsWith("/v3/api-docs/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String key = request.getHeader("X-Tenant-Key");
        String authorization = request.getHeader("Authorization");
        if (key == null && authorization != null && authorization.startsWith("Bearer ")) {
            key = authorization.substring(7).trim();
        }
        boolean localProfile = environment.acceptsProfiles(Profiles.of("local"));
        if (key == null && localProfile) {
            key = devKey;
        }
        if (key == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Tenant API key is required");
            return;
        }
        String keyHash = sha256(key);
        if (!localProfile && LOCAL_SEED_KEY_HASH.equals(keyHash)) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Development tenant key is disabled");
            return;
        }
        Optional<Tenant> tenant = tenants.findByApiKeyHash(keyHash);
        if (tenant.isEmpty()) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unknown tenant API key");
            return;
        }
        TenantContext.set(tenant.get());
        try {
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte b : digest) result.append(String.format("%02x", b));
            return result.toString();
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
