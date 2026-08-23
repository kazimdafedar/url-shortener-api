package com.kazim.urlshortener.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kazim.urlshortener.config.TestRedisConfig;
import com.kazim.urlshortener.domain.ShortUrl;
import com.kazim.urlshortener.repository.ShortUrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestRedisConfig.class)
class UrlShortenerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ShortUrlRepository shortUrlRepository;

    @BeforeEach
    void cleanDatabase() {
        shortUrlRepository.deleteAll();
    }

    @Nested
    @DisplayName("Shorten URL")
    class Shorten {

        @Test
        void createsShortUrl() throws Exception {
            mockMvc.perform(post("/api/v1/urls")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"originalUrl":"https://example.com/page","expiresInDays":30}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.shortCode").isNotEmpty())
                    .andExpect(jsonPath("$.shortUrl").value(org.hamcrest.Matchers.containsString("http://localhost:8080/")))
                    .andExpect(jsonPath("$.originalUrl").value("https://example.com/page"))
                    .andExpect(jsonPath("$.expiresAt").isNotEmpty());
        }

        @Test
        void customAliasWorks() throws Exception {
            mockMvc.perform(post("/api/v1/urls")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"originalUrl":"https://example.com","customAlias":"my-link"}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.shortCode").value("my-link"));
        }

        @Test
        void duplicateAliasReturns409() throws Exception {
            String body = """
                    {"originalUrl":"https://example.com","customAlias":"taken"}
                    """;
            mockMvc.perform(post("/api/v1/urls").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isCreated());

            mockMvc.perform(post("/api/v1/urls").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("alias_taken"));
        }

        @Test
        void idempotentForSameOwnerAndUrl() throws Exception {
            String body = """
                    {"originalUrl":"https://example.com/idempotent"}
                    """;
            MvcResult first = mockMvc.perform(post("/api/v1/urls")
                            .header("X-API-Key", "owner-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andReturn();

            MvcResult second = mockMvc.perform(post("/api/v1/urls")
                            .header("X-API-Key", "owner-1")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andReturn();

            JsonNode firstCode = objectMapper.readTree(first.getResponse().getContentAsString()).get("shortCode");
            JsonNode secondCode = objectMapper.readTree(second.getResponse().getContentAsString()).get("shortCode");
            org.junit.jupiter.api.Assertions.assertEquals(firstCode.asText(), secondCode.asText());
        }
    }

    @Nested
    @DisplayName("Redirect flow")
    class Redirect {

        @Test
        void redirectReturns302() throws Exception {
            MvcResult created = mockMvc.perform(post("/api/v1/urls")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"originalUrl":"https://redirect-target.com"}
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();

            String shortCode = objectMapper.readTree(created.getResponse().getContentAsString())
                    .get("shortCode").asText();

            mockMvc.perform(get("/" + shortCode))
                    .andExpect(status().isFound())
                    .andExpect(header().string("Location", "https://redirect-target.com"));
        }

        @Test
        void unknownCodeReturns404() throws Exception {
            mockMvc.perform(get("/unknown-code"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("not_found"));
        }

        @Test
        void expiredLinkReturns410() throws Exception {
            ShortUrl expired = new ShortUrl();
            expired.setShortCode("expired1");
            expired.setOriginalUrl("https://expired.com");
            expired.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
            shortUrlRepository.save(expired);

            mockMvc.perform(get("/expired1"))
                    .andExpect(status().isGone())
                    .andExpect(jsonPath("$.error").value("expired"));
        }
    }

    @Nested
    @DisplayName("Analytics")
    class Analytics {

        @Test
        void statsAfterClicks() throws Exception {
            MvcResult created = mockMvc.perform(post("/api/v1/urls")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"originalUrl":"https://stats-example.com"}
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();

            String shortCode = objectMapper.readTree(created.getResponse().getContentAsString())
                    .get("shortCode").asText();

            mockMvc.perform(get("/" + shortCode).header("Referer", "https://google.com"))
                    .andExpect(status().isFound());
            mockMvc.perform(get("/" + shortCode).header("Referer", "https://google.com"))
                    .andExpect(status().isFound());

            Thread.sleep(300);

            mockMvc.perform(get("/api/v1/urls/" + shortCode + "/stats"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.clicks", greaterThanOrEqualTo(2)))
                    .andExpect(jsonPath("$.uniqueClicks", greaterThanOrEqualTo(1)))
                    .andExpect(jsonPath("$.lastClicked", notNullValue()))
                    .andExpect(jsonPath("$.clicksByDay").isMap())
                    .andExpect(jsonPath("$.topReferrers", hasSize(greaterThanOrEqualTo(1))));
        }
    }

    @Nested
    @DisplayName("Metadata and delete")
    class Metadata {

        @Test
        void getMetadata() throws Exception {
            MvcResult created = mockMvc.perform(post("/api/v1/urls")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"originalUrl":"https://meta.com","customAlias":"meta-link"}
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();

            String shortCode = objectMapper.readTree(created.getResponse().getContentAsString())
                    .get("shortCode").asText();

            mockMvc.perform(get("/api/v1/urls/" + shortCode))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.originalUrl").value("https://meta.com"));
        }

        @Test
        void deleteRemovesUrl() throws Exception {
            MvcResult created = mockMvc.perform(post("/api/v1/urls")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"originalUrl":"https://delete-me.com","customAlias":"del-me"}
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn();

            String shortCode = objectMapper.readTree(created.getResponse().getContentAsString())
                    .get("shortCode").asText();

            mockMvc.perform(delete("/api/v1/urls/" + shortCode))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/" + shortCode))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("Actuator")
    class Actuator {

        @Test
        void healthIsUp() throws Exception {
            mockMvc.perform(get("/actuator/health"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"));
        }
    }
}
