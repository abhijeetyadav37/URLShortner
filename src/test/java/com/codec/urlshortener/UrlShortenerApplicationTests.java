package com.codec.urlshortener;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
        "spring.h2.console.enabled=false"
})
@AutoConfigureMockMvc
class UrlShortenerApplicationTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void createRedirectAndTrackClicks() throws Exception {
        mvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/page\",\"customAlias\":\"demo1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortCode").value("demo1"));

        mvc.perform(get("/demo1"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/page"));

        mvc.perform(get("/api/urls/demo1/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClicks").value(1))
                .andExpect(jsonPath("$.recentClicks.length()").value(1));
    }

    @Test
    void generatesRandomCodeWhenNoAlias() throws Exception {
        mvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.org\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortCode").isNotEmpty());
    }

    @Test
    void rejectsInvalidUrl() throws Exception {
        mvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"ftp://example.com\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDuplicateAlias() throws Exception {
        String body = "{\"url\":\"https://example.com\",\"customAlias\":\"dupe1\"}";
        mvc.perform(post("/api/urls").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/urls").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void unknownCodeReturns404() throws Exception {
        mvc.perform(get("/doesnotexist")).andExpect(status().isNotFound());
    }

    @Test
    void deleteRemovesLink() throws Exception {
        mvc.perform(post("/api/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com\",\"customAlias\":\"gone1\"}"))
                .andExpect(status().isCreated());
        mvc.perform(delete("/api/urls/gone1")).andExpect(status().isNoContent());
        mvc.perform(get("/gone1")).andExpect(status().isNotFound());
    }
}
