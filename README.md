# URL Shortener API

[![CI](https://github.com/kazimdafedar/url-shortener-api/actions/workflows/ci.yml/badge.svg)](https://github.com/kazimdafedar/url-shortener-api/actions/workflows/ci.yml)
[![Java](https://img.shields.io/badge/Java-25-orange.svg)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5-green.svg)](https://spring.io/projects/spring-boot)
[![Redis](https://img.shields.io/badge/Redis-Cache--Aside-DC382D.svg?logo=redis&logoColor=white)](https://redis.io/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-336791.svg?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

A production-style **URL shortener with analytics** — built as a system-design portfolio piece demonstrating read-heavy optimization, cache-aside, async writes, rate limiting, and graceful degradation.

Built by [Kazim Dafedar](https://github.com/kazimdafedar) to complement [expense-tracker-api](https://github.com/kazimdafedar/expense-tracker-api) and [ai-assistant-platform](https://github.com/kazimdafedar/ai-assistant-platform).

## Features

- Shorten URLs with optional custom alias and expiration
- Idempotent shortening per owner (`X-API-Key` header)
- Fast redirects with Redis cache-aside (302)
- Async click analytics (non-blocking redirect path)
- Stats: clicks, unique clicks (IP hash), clicks by day, top referrers
- Redis-based rate limiting (100 shorten requests/minute per IP)
- Graceful Redis fallback to PostgreSQL
- Swagger UI, Actuator health (DB + Redis)
- Docker Compose, GitHub Actions CI, 20+ tests

## Tech stack

| Layer | Tools |
|-------|-------|
| Backend | Java 25, Spring Boot 3.5, Spring Data JPA |
| Cache | Redis (cache-aside, rate limiting) |
| Database | PostgreSQL 16 |
| API docs | SpringDoc OpenAPI |
| Testing | JUnit 5, MockMvc, H2, in-memory Redis mock |
| Containers | Docker, Docker Compose |

## Architecture

```mermaid
flowchart TB
    Client([Client]) -->|"POST /api/v1/urls"| API["Spring Boot API"]
    Client -->|"GET /:code"| API

    API --> RL["Redis Rate Limiter"]
    API --> RedisCache["Redis Cache"]
    API --> PG[(PostgreSQL)]

    API -->|async| Analytics["Click Event Writer"]
    Analytics --> PG

    RedisCache -->|miss| PG
    RedisCache -->|hit| Redirect["302 Redirect"]
    PG --> Redirect
```

<details>
<summary>ASCII diagram (fallback)</summary>

```
                         ┌─────────┐
                         │ Client  │
                         └────┬────┘
              POST /api/v1/urls │ GET /:code
                              ▼
                    ┌──────────────────┐
                    │ Spring Boot API  │
                    └────────┬─────────┘
         ┌───────────────────┼───────────────────┐
         │                   │                   │
         ▼                   ▼                   ▼
┌─────────────────┐  ┌─────────────────┐  ┌──────────────┐
│ Redis Rate      │  │ Redis Cache     │  │ PostgreSQL   │
│ Limiter         │  └────────┬────────┘  └──────▲───────┘
└─────────────────┘           │                  │
                         miss │ hit              │
                              ▼                  │
                    ┌─────────────────┐          │
                    │ 302 Redirect    │◄─────────┘
                    └─────────────────┘

Spring Boot API ──async──► Click Event Writer ──► PostgreSQL
```

</details>

### Request flow — redirect (hot path)

```
GET /abc123
  │
  ├─► Redis GET url:abc123 ──hit──► validate TTL ──► 302 (async log click)
  │
  └─► miss ──► PostgreSQL lookup ──► populate cache ──► 302 (async log click)
```

## System design decisions

### Read vs write ratio

URL shorteners are **extremely read-heavy** (~100:1 or higher redirect-to-create ratio). The architecture optimizes the redirect path:

- **O(1) Redis lookup** for cached short codes
- **Indexed PostgreSQL** fallback on cache miss (`short_code` unique index)
- **Async analytics writes** so redirects never wait on click inserts

### Caching strategy (cache-aside)

| Aspect | Decision |
|--------|----------|
| Pattern | Cache-aside — app reads Redis first, loads DB on miss, writes back |
| Key format | `url:{shortCode}` → JSON `{ originalUrl, expiresAt }` |
| TTL | Default 1 hour, or time-until-link-expiry (whichever is shorter) |
| Invalidation | On DELETE (soft delete + cache eviction) |
| Fallback | If Redis is down, log warning and serve from PostgreSQL only |

### Async analytics

Click events (timestamp, referrer, user agent, **hashed IP**) are persisted via `@Async` thread pool. The redirect returns immediately — analytics lag of a few ms is acceptable for this use case.

### Key generation strategies

| Strategy | Pros | Cons | Used here |
|----------|------|------|-----------|
| **Auto-increment + Base62** | Short, sequential, no collisions, fast | Predictable/enumerable codes | **Default** |
| **Secure random (e.g. 7-char)** | Unpredictable, harder to scrape | Collision checks needed, slightly longer | Documented alternative |
| **Custom alias** | Brand-friendly | Must handle 409 conflicts | Supported |

This project uses **auto-increment ID → Base62** for default codes because it is simple, collision-free, and index-friendly. Random hashes trade predictability for opacity — better when codes must not be guessable.

### Rate limiting

Redis `INCR` with 1-minute TTL per client IP on the shorten endpoint. Returns **429 Too Many Requests** when exceeded. If Redis is unavailable, requests are allowed (fail-open with warning).

### Scaling to 100M redirects/day

| Component | Scale approach |
|-----------|----------------|
| **API** | Horizontal pod autoscaling behind a load balancer |
| **Redis** | Redis Cluster or ElastiCache; cache hot codes (~80/20 rule) |
| **PostgreSQL** | Read replicas for analytics; primary for writes |
| **Analytics** | Decouple to Kafka/SQS → batch insert or ClickHouse for OLAP |
| **CDN** | Cache 302 responses at edge for ultra-hot links (optional) |

~100M/day ≈ **1,200 req/s average**, ~5–10K peak — achievable with 4–8 API instances, Redis cluster, and async analytics pipeline.

### Tradeoffs

| Choice | Benefit | Cost |
|--------|---------|------|
| Cache-aside vs write-through | Simple, redirect stays fast | Possible stale cache until TTL |
| Async click logging | Sub-ms redirect latency | Analytics may lag slightly on crash |
| Soft delete | Audit trail, safer | Storage grows; periodic cleanup needed |
| IP hashing | Privacy-friendly analytics | Cannot geo-target without separate pipeline |
| Fail-open rate limit | Availability when Redis down | Abuse possible during outage |

## API endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/urls` | Create short URL |
| GET | `/api/v1/urls/{shortCode}` | Get metadata |
| GET | `/api/v1/urls/{shortCode}/stats` | Analytics |
| DELETE | `/api/v1/urls/{shortCode}` | Soft delete |
| GET | `/{shortCode}` | Redirect (302) |

Swagger UI: `/swagger-ui.html` · Health: `/actuator/health`

## Quick start (Docker)

```bash
git clone git@github.com-personal:kazimdafedar/url-shortener-api.git
cd url-shortener-api
docker compose up --build
```

API runs at `http://localhost:8080`.

## Local development

**Requirements:** JDK 25+, Maven 3.9+, PostgreSQL, Redis

```bash
docker compose up db redis -d
mvn spring-boot:run
mvn verify
```

## Example usage

```bash
# Shorten a URL
curl -X POST http://localhost:8080/api/v1/urls \
  -H "Content-Type: application/json" \
  -H "X-API-Key: my-api-key" \
  -d '{"originalUrl":"https://example.com/long/path","expiresInDays":30}'

# Custom alias
curl -X POST http://localhost:8080/api/v1/urls \
  -H "Content-Type: application/json" \
  -d '{"originalUrl":"https://example.com","customAlias":"my-link"}'

# Get metadata
curl http://localhost:8080/api/v1/urls/my-link

# Analytics
curl http://localhost:8080/api/v1/urls/my-link/stats

# Redirect (browser or curl -L)
curl -I http://localhost:8080/my-link

# Delete
curl -X DELETE http://localhost:8080/api/v1/urls/my-link
```

## Database schema

```sql
-- short_urls
CREATE INDEX idx_short_code ON short_urls (short_code);          -- unique, redirect lookup
CREATE INDEX idx_owner_original ON short_urls (owner_id, original_url);  -- idempotency

-- click_events
CREATE INDEX idx_click_short_code ON click_events (short_code);  -- analytics
CREATE INDEX idx_click_timestamp ON click_events (clicked_at);   -- time-series queries
```

## Project structure

```
src/main/java/com/kazim/urlshortener/
├── config/          # Redis, async, OpenAPI
├── controller/      # REST + redirect
├── domain/          # JPA entities
├── dto/             # Request/response records
├── exception/       # Global exception handler
├── repository/      # Spring Data JPA
├── service/         # Business logic, cache, rate limit
└── util/            # Base62, URL validator, IP hasher
```

## License

MIT — see [LICENSE](LICENSE).
