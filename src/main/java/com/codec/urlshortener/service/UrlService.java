package com.codec.urlshortener.service;

import com.codec.urlshortener.dto.CreateUrlRequest;
import com.codec.urlshortener.dto.StatsResponse;
import com.codec.urlshortener.dto.StatsResponse.ClickInfo;
import com.codec.urlshortener.dto.StatsResponse.DayCount;
import com.codec.urlshortener.dto.UrlResponse;
import com.codec.urlshortener.exception.ConflictException;
import com.codec.urlshortener.exception.GoneException;
import com.codec.urlshortener.exception.NotFoundException;
import com.codec.urlshortener.model.ClickEvent;
import com.codec.urlshortener.model.ShortUrl;
import com.codec.urlshortener.repository.ClickEventRepository;
import com.codec.urlshortener.repository.ShortUrlRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
public class UrlService {

    private static final String ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyz";
    private static final int CODE_LENGTH = 7;
    private static final int MAX_ATTEMPTS = 10;
    private static final Set<String> RESERVED = Set.of("api", "h2-console", "error", "static", "index");

    private final ShortUrlRepository urlRepository;
    private final ClickEventRepository clickRepository;
    private final SecureRandom random = new SecureRandom();

    public UrlService(ShortUrlRepository urlRepository, ClickEventRepository clickRepository) {
        this.urlRepository = urlRepository;
        this.clickRepository = clickRepository;
    }

    @Transactional
    public ShortUrl create(CreateUrlRequest request) {
        String target = validateUrl(request.url());

        String code;
        if (request.customAlias() != null && !request.customAlias().isBlank()) {
            code = request.customAlias().trim().toLowerCase();
            if (RESERVED.contains(code)) {
                throw new ConflictException("Alias '" + code + "' is reserved");
            }
            if (urlRepository.existsByShortCode(code)) {
                throw new ConflictException("Alias '" + code + "' is already taken");
            }
        } else {
            code = generateUniqueCode();
        }

        ShortUrl entity = new ShortUrl();
        entity.setShortCode(code);
        entity.setOriginalUrl(target);
        entity.setCreatedAt(Instant.now());
        if (request.expiresInDays() != null) {
            entity.setExpiresAt(Instant.now().plus(Duration.ofDays(request.expiresInDays())));
        }
        return urlRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public List<ShortUrl> listAll() {
        return urlRepository.findAllByOrderByCreatedAtDesc();
    }

    /** Resolves a short code, records the click and returns the original URL. */
    @Transactional
    public String resolveAndTrack(String code, String ip, String userAgent, String referer) {
        ShortUrl url = findByCode(code);
        if (url.isExpired()) {
            throw new GoneException("This short link has expired");
        }
        String target = url.getOriginalUrl();

        ClickEvent event = new ClickEvent();
        event.setShortUrl(url);
        event.setClickedAt(Instant.now());
        event.setIpAddress(truncate(ip, 64));
        event.setUserAgent(truncate(userAgent, 500));
        event.setReferer(truncate(referer, 500));
        clickRepository.save(event);

        urlRepository.incrementClickCount(url.getId());
        return target;
    }

    @Transactional(readOnly = true)
    public StatsResponse stats(String code, String baseUrl) {
        ShortUrl url = findByCode(code);
        List<ClickEvent> events = clickRepository.findByShortUrlIdOrderByClickedAtDesc(url.getId());

        Map<LocalDate, Long> perDay = events.stream().collect(Collectors.groupingBy(
                e -> e.getClickedAt().atZone(ZoneOffset.UTC).toLocalDate(),
                TreeMap::new,
                Collectors.counting()));

        List<DayCount> daily = perDay.entrySet().stream()
                .map(e -> new DayCount(e.getKey(), e.getValue()))
                .toList();

        List<ClickInfo> recent = events.stream()
                .limit(10)
                .map(e -> new ClickInfo(e.getClickedAt(), e.getIpAddress(), e.getUserAgent(), e.getReferer()))
                .toList();

        return new StatsResponse(UrlResponse.from(url, baseUrl), url.getClickCount(), daily, recent);
    }

    @Transactional
    public void delete(String code) {
        ShortUrl url = findByCode(code);
        clickRepository.removeAllForUrl(url.getId());
        urlRepository.delete(url);
    }

    private ShortUrl findByCode(String code) {
        return urlRepository.findByShortCode(code.toLowerCase())
                .orElseThrow(() -> new NotFoundException("Short link '" + code + "' not found"));
    }

    private String validateUrl(String raw) {
        String url = raw.trim();
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            boolean httpScheme = scheme != null
                    && (scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"));
            if (!httpScheme || uri.getHost() == null) {
                throw new IllegalArgumentException("URL must be a valid http or https address");
            }
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException("URL is not valid: " + ex.getReason());
        }
        return url;
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            StringBuilder sb = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (!urlRepository.existsByShortCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique short code, please retry");
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
