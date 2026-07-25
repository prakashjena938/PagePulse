package com.digitalheroes.pagepulse.dto;

/**
 * The JSON report returned to the client for a successfully audited page.
 */
public record AuditReport(
        String url,
        int httpStatus,
        long responseTimeMs,
        String pageTitle,
        String metaDescription,
        int h1Count,
        int imagesMissingAlt,
        int totalImages,
        long approximateWordCount
) {
}
