package com.digitalheroes.pagepulse.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Incoming request body for POST /api/audit
 * Design decision: kept as a simple record rather than a full class.
 * The only field we accept from the client is the raw URL string -
 * validation and normalization happen in the service layer, not here,
 * so we can return rich, specific error messages instead of a generic
 * 400 from bean validation alone.
 */
public record AuditRequest(
        @NotBlank(message = "url must not be blank")
        String url
) {
}
