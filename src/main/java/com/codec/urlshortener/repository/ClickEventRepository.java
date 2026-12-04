package com.codec.urlshortener.repository;

import com.codec.urlshortener.model.ClickEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {

    List<ClickEvent> findByShortUrlIdOrderByClickedAtDesc(Long shortUrlId);

    @Modifying
    @Query("delete from ClickEvent c where c.shortUrl.id = :urlId")
    int removeAllForUrl(@Param("urlId") Long urlId);
}
