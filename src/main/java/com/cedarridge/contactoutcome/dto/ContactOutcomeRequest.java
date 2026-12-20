package com.cedarridge.contactoutcome.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

public record ContactOutcomeRequest(
    @NotBlank String mbrId,
    @NotBlank String idempotencyKey,
    @NotBlank String channel,
    @NotBlank String outcome,
    @NotNull OffsetDateTime occurredAt
) {}
