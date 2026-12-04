package com.codec.urlshortener.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record StatsResponse(
        UrlResponse url,
        long totalClicks,
        List<DayCount> clicksByDay,
        List<ClickInfo> recentClicks) {

    public record DayCount(LocalDate date, long clicks) {
    }

    public record ClickInfo(Instant clickedAt, String ipAddress, String userAgent, String referer) {
    }
}
