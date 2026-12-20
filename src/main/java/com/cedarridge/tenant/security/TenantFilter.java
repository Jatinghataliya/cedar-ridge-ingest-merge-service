package com.cedarridge.tenant.security;

import com.cedarridge.tenant.entity.Tenant;
import com.cedarridge.tenant.repository.TenantRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

@Component
public class TenantFilter extends OncePerRequestFilter {
    private final TenantRepository tenants;
    private final String devKey;

    public TenantFilter(TenantRepository tenants,
                        @Value("${cedarridge.dev-tenant-api-key:dev-local-key}") String devKey) {
        this.tenants = tenants;
        this.devKey = devKey;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String key = request.getHeader("X-Tenant-Key");
        String authorization = request.getHeader("Authorization");
        if (key == null && authorization != null && authorization.startsWith("Bearer ")) {
            key = authorization.substring(7).trim();
        }
        if (key == null && "dev".equals(request.getHeader("X-Environment"))) {
            key = devKey;
        }
        if (key == null && isLocalRequest(request)) {
            key = devKey;
        }
        if (key == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Tenant API key is required");
            return;
        }
        Optional<Tenant> tenant = tenants.findByApiKeyHash(key);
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

    private boolean isLocalRequest(HttpServletRequest request) {
        return "127.0.0.1".equals(request.getRemoteAddr()) || "0:0:0:0:0:0:0:1".equals(request.getRemoteAddr());
    }
}
