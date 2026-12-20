package com.cedarridge.tenant.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "tenant")
public class Tenant {
    @Id
    private UUID id;
    private String name;
    @Column(name = "api_key_hash", nullable = false, unique = true, length = 64)
    private String apiKeyHash;
    @Column(name = "created_at")
    private OffsetDateTime createdAt;
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    protected Tenant() {}

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = OffsetDateTime.now();
    }

    public Tenant(UUID id, String name, String apiKeyHash) {
        if (id == null) throw new IllegalArgumentException("Tenant id is required");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Tenant name is required");
        if (apiKeyHash == null || !apiKeyHash.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Tenant API key hash must be lowercase SHA-256 hex");
        }
        this.id = id;
        this.name = name;
        this.apiKeyHash = apiKeyHash;
        this.createdAt = OffsetDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getApiKeyHash() { return apiKeyHash; }
}
