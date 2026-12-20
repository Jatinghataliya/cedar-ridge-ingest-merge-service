package com.cedarridge.tenant.security;

import com.cedarridge.tenant.entity.Tenant;

public final class TenantContext {
    private static final ThreadLocal<Tenant> CURRENT = new ThreadLocal<>();

    private TenantContext() {}

    public static void set(Tenant tenant) { CURRENT.set(tenant); }
    public static Tenant current() {
        Tenant tenant = CURRENT.get();
        if (tenant == null) throw new IllegalStateException("Tenant context is required");
        return tenant;
    }
    public static void clear() { CURRENT.remove(); }
}
