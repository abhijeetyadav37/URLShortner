package com.codec.urlshortener.dto;

import com.codec.urlshortener.model.ShortUrl;

import java.time.Instant;

public record UrlResponse(
        String shortCode,
        String shortUrl,
        String originalUrl,
        Instant createdAt,
        Instant expiresAt,
        long clickCount,
        boolean expired) {

    public static UrlResponse from(ShortUrl u, String baseUrl) {
        return new UrlResponse(
                u.getShortCode(),
                baseUrl + "/" + u.getShortCode(),
                u.getOriginalUrl(),
                u.getCreatedAt(),
                u.getExpiresAt(),
                u.getClickCount(),
                u.isExpired());
    }
}
