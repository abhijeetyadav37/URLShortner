package com.codec.urlshortener.controller;

import com.codec.urlshortener.dto.CreateUrlRequest;
import com.codec.urlshortener.dto.StatsResponse;
import com.codec.urlshortener.dto.UrlResponse;
import com.codec.urlshortener.model.ShortUrl;
import com.codec.urlshortener.service.UrlService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/urls")
public class UrlApiController {

    private final UrlService service;
    private final String configuredBaseUrl;

    public UrlApiController(UrlService service, @Value("${app.base-url:}") String configuredBaseUrl) {
        this.service = service;
        this.configuredBaseUrl = configuredBaseUrl;
    }

    @PostMapping
    public ResponseEntity<UrlResponse> create(@Valid @RequestBody CreateUrlRequest request) {
        ShortUrl saved = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{code}/stats")
                .buildAndExpand(saved.getShortCode())
                .toUri();
        return ResponseEntity.created(location).body(UrlResponse.from(saved, baseUrl()));
    }

    @GetMapping
    public List<UrlResponse> list() {
        String base = baseUrl();
        return service.listAll().stream().map(u -> UrlResponse.from(u, base)).toList();
    }

    @GetMapping("/{code}/stats")
    public StatsResponse stats(@PathVariable("code") String code) {
        return service.stats(code, baseUrl());
    }

    @DeleteMapping("/{code}")
    public ResponseEntity<Void> delete(@PathVariable("code") String code) {
        service.delete(code);
        return ResponseEntity.noContent().build();
    }

    private String baseUrl() {
        if (configuredBaseUrl != null && !configuredBaseUrl.isBlank()) {
            return configuredBaseUrl.replaceAll("/+$", "");
        }
        return ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
    }
}
