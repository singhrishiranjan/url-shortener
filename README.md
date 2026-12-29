# URL Shortener & Click Analytics API 
[![CI](https://github.com/singhrishiranjan/url-shortener/actions/workflows/main.yml/badge.svg)](https://github.com/singhrishiranjan/url-shortener/actions/workflows/main.yml)

[![Live Demo](https://img.shields.io/badge/Live_Demo-Swagger_UI-85EA2D?style=for-the-badge&logo=swagger&logoColor=black)](https://url-shortener-tf4v.onrender.com/swagger-ui/index.html)


A URL shortener REST API built with **Java 21, Spring Boot, PostgreSQL and Redis**. It generates random
7-character Base62 codes, redirects through a **Redis cache-aside layer**, protects itself with **per-IP rate
limiting**, counts clicks **asynchronously**, and ships with Flyway migrations, Testcontainers-based tests,
Swagger UI, a multi-stage Docker image and CI.

## Features

- Create short links with an optional expiry time (`expiresAt`)
- `302` redirects served from Redis when possible, falling back to PostgreSQL
- Expired links answer `410 Gone`; unknown codes answer `404`
- Click statistics per link (`GET /api/urls/{code}/stats`)
- Per-IP rate limiting (separate limits for creating links and everything else), returning `429` + `Retry-After`
- One consistent JSON error format for every failure
- Interactive API docs (Swagger UI) and a health endpoint

## Architecture

```mermaid
flowchart LR
    Client -->|HTTP| API[Spring Boot API]
    API -->|cache lookup and rate-limit counters| Redis[(Redis)]
    API -->|on cache miss| PG[(PostgreSQL)]
    API -.->|async click counter| Pool[Click executor]
    Pool -.-> PG
```

Redirect flow (`GET /{code}`):

```mermaid
sequenceDiagram
    participant C as Client
    participant A as API
    participant R as Redis
    participant P as PostgreSQL
    C->>A: GET /{code}
    A->>R: rate-limit check (atomic Lua script)
    A->>R: GET url:{code}
    alt cache hit
        R-->>A: original URL
    else cache miss
        A->>P: SELECT by short_code
        P-->>A: row or nothing
        A->>R: SET url:{code} with TTL
    end
    A--)P: async: click_count + 1
    A-->>C: 302 Location
```

## Quick start

Requirements: Docker (with Compose).

```bash
git clone https://github.com/singhrishiranjan/url-shortener.git
cd url-shortener
docker compose up --build -d
```

Wait until `docker compose ps` shows all services `healthy` (about 40 seconds), then open
**http://localhost:8080/swagger-ui.html**.

```bash
# create a link
curl -s -X POST http://localhost:8080/api/urls \
  -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com/some/very/long/path","expiresAt":"2027-12-31T23:59:59Z"}'

# follow it (use the shortCode from the response)
curl -i http://localhost:8080/<shortCode>

# statistics
curl -s http://localhost:8080/api/urls/<shortCode>/stats
```

Stop everything with `docker compose down` (add `-v` to also delete the database).

### Local development

```bash
docker compose up -d postgres redis   # only the infrastructure
./mvnw spring-boot:run                # the app on http://localhost:8080
```

### Tests

```bash
./mvnw verify    # needs Docker: integration tests start PostgreSQL and Redis with Testcontainers
```
A JaCoCo coverage report is written to `target/site/jacoco/index.html`.

## Deployment

The application is deployed using the following services:

| Component | Platform | Purpose |
|---|---|---|
| Backend API | [Render](https://render.com/) | Hosts the Spring Boot application |
| PostgreSQL | [Neon](https://neon.tech/) | Managed PostgreSQL database |
| Redis | [Upstash](https://upstash.com/) | Managed Redis instance for caching and rate limiting |

Database credentials and service connection details are managed through environment variables and are not hardcoded in the application.

## API

| Method | Path | Success | Errors |
|---|---|---|---|
| `POST` | `/api/urls` | `201` + `Location` + JSON body | `400` validation, `429` rate limit |
| `GET` | `/{code}` | `302` + `Location` | `404` unknown, `410` expired, `429` |
| `GET` | `/api/urls/{code}/stats` | `200` JSON | `404`, `429` |
| `GET` | `/actuator/health` | `200` `{"status":"UP"}` | |

Every error uses the same shape:

```json
{
  "timestamp": "2026-12-20T10:15:30Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/urls",
  "fieldErrors": [ { "field": "originalUrl", "message": "must use http or https" } ]
}
```
`fieldErrors` appears only for validation failures.

## Configuration

Everything has a development default and can be overridden with environment variables.

| Property | Env variable | Default | Purpose |
|---|---|---|---|
| `app.base-url` | `APP_BASE_URL` | `http://localhost:8080` | Used to build `shortUrl` |
| `app.cache.enabled` | `APP_CACHE_ENABLED` | `true` | Redis caching on/off |
| `app.cache.default-ttl` | `APP_CACHE_DEFAULTTTL` | `24h` | Upper bound for cache TTL |
| `app.ratelimit.enabled` | `APP_RATELIMIT_ENABLED` | `true` | Rate limiting on/off |
| `app.ratelimit.create-per-minute` | `APP_RATELIMIT_CREATEPERMINUTE` | `20` | Link creations per IP per minute |
| `app.ratelimit.default-per-minute` | `APP_RATELIMIT_DEFAULTPERMINUTE` | `100` | Other requests per IP per minute |
| `spring.datasource.*` | `SPRING_DATASOURCE_URL`, `_USERNAME`, `_PASSWORD` | local Postgres | Database |
| `spring.data.redis.host` | `SPRING_DATA_REDIS_HOST` | `localhost` | Redis |

## Design decisions

- **Short codes: random number, Base62, retry on collision.** A random number in `[62^6, 62^7)` from
  `SecureRandom` is Base62-encoded, so every code is exactly 7 characters and cannot be guessed or enumerated
  (about 3.46 trillion possibilities). Uniqueness is enforced by the database's unique constraint. The service
  inserts and retries (up to 5 times) only when that specific constraint is violated; a check-then-insert would
  have a race condition. Each attempt runs in its own transaction, because Postgres aborts a transaction after a
  failed statement.
- **`302`, not `301`.** Browsers cache `301` permanently, which would hide repeat clicks from the server and
  make click counts and expiry unreliable. Responses also send `Cache-Control: no-store`.
- **Cache-aside with expiry-aware TTL.** On a cache miss the app reads PostgreSQL and stores the URL in Redis
  with `TTL = min(24h, time until expiry)`, so a key can never outlive its link. Expired links are never cached.
  The redirect path deliberately has no database transaction, so a cache hit never borrows a DB connection.
- **Redis is optional.** Every Redis failure degrades to a cache miss, and the rate limiter *fails open*.
  Redis calls have 500 ms timeouts so a sick Redis cannot stall requests. (Trade-off: during an outage the
  rate limit is not enforced.) Redis is therefore excluded from the health check; the app is healthy without it.
- **Atomic rate limiting.** A fixed window per IP and bucket, implemented as one Redis Lua script
  (`INCR` + `EXPIRE` on first hit), so the counter cannot be left without an expiry. Known trade-off: a client
  can burst up to 2x the limit around a window boundary; a token bucket would smooth that.
- **Best-effort async click counting.** Each successful `GET` enqueues a click on a small bounded thread pool,
  which runs a single atomic `UPDATE ... SET click_count = click_count + 1`. If the queue (500) is full the click
  is dropped and counted in the `clicks.dropped` metric rather than slowing the redirect. `HEAD` requests are not
  counted. At larger scale I would batch counters in Redis and flush them to PostgreSQL periodically.
- **Validation rules.** Only `http`/`https` URLs, at most 2048 characters, no embedded credentials, and no links
  pointing back at this service (which would create redirect loops). Messages never echo user input.
- **Schema under version control.** Flyway owns the schema; Hibernate runs in `validate` mode.
- **Testable time.** Business logic takes an injected `Clock`, so expiry is tested with a frozen clock; a single
  real-time test covers the real clock and database.

## Testing

- **Unit tests** (JUnit 5, Mockito, AssertJ): Base62, code generation, URL validator, service logic including
  collision retries and expiry boundaries, cache TTL rules, rate-limit interceptor, error mapping.
- **Integration tests** (Spring Boot + Testcontainers with real PostgreSQL and Redis, MockMvc): create, redirect
  and stats flows; 404/410; validation and error format; cache population and TTL; Redis unavailable; rate
  limiting per client and bucket; 100 concurrent creations with unique codes; 50 parallel clicks counted exactly.

## Benchmark

**Question:** how does the Redis cache-aside layer affect redirect latency and capacity?

**Setup:**
**Setup:** Intel(R) Core(TM) i5-14450HX, 10 CPU cores / 16 threads, 24 GB physical RAM, Ubuntu 26.04.1 LTS on WSL2; app, PostgreSQL 16 and Redis 7 in Docker Compose on one
machine; 100,000 links; 2,000 sampled codes with skewed traffic (the hottest link receives about 8% of requests);
k6 constant arrival rate, 30 s warm-up + 60 s measurement, rate limiting off, redirects not followed, Redis
flushed before each run; 3 runs per data point in alternating cache order (off, on, on, off, off, on), median
reported. Reproduce with `benchmark/run.sh`.

| Target req/s | Cache | p50 | p95 (min-max) | p99 | Failed |
|---|---|---|---|---|---|
| 3000 | off | 0.41 ms | 0.55 ms (0.52-0.56) | 0.83 ms | 0% |
| 3000 | on  | 0.42 ms | 0.58 ms (0.57-0.58) | 1.00 ms | 0% |
| 5000 | off | 0.49 ms | 0.68 ms (0.67-0.69) | 1.78 ms | 0% |
| 5000 | on  | 0.49 ms | 0.70 ms (0.68-0.72) | 1.79 ms | 0% |

**Findings**
- Redirects sustained 5,000 req/s (and 6,000 req/s in an earlier single run) with p95 under 0.8 ms and no
  errors, in both modes.
- The cache did not improve latency here: median latency was equal, and p95 was consistently about 20 µs (3-4%)
  higher with the cache. The cache itself worked (about 99% hit ratio). With PostgreSQL on the same machine and
  the whole dataset in memory, an indexed lookup costs about as much as a Redis round trip. The cache should
  pay off when the database is remote, loaded, or larger than memory.
- Click counting is the capacity limit: asynchronous writes saturate at about 3,000 clicks/s. Above that,
  clicks are dropped and counted instead of slowing redirects. In every run, recorded + dropped clicks equalled
  the number of requests exactly.

**Caveats:** single machine shared with the load generator; no network latency to the database; small effect
sizes (about 20 µs) from 3 runs per point. **Next step:** batch click counters in Redis and flush them to
PostgreSQL periodically.

## Project structure

```
src/main/java/.../
  analytics/    async click recording and executor config
  api/          controllers, DTO records, global exception handler, URL validator
  cache/        Redis URL cache
  config/       typed properties, Clock, OpenAPI, web config
  persistence/  JPA entity and repository
  ratelimit/    limiter (Lua), interceptor, exception
  service/      UrlService, Base62, short-code generation, domain exceptions
src/main/resources/db/migration/   Flyway migrations
```

## Known limitations

- No accounts or authentication; anyone can create links, and stats are public.
- No update or delete endpoints, so cached entries are never invalidated explicitly.
- Expired rows are not cleaned up (expiry is checked on access).
- Sequential-looking abuse (spam, phishing destinations) is not filtered beyond URL validation.
- Hostnames with underscores or non-ASCII characters must be given in punycode; URLs with spaces must be percent-encoded.
- A trailing slash (`/abc1234/`) is not treated as the same link.
- Behind a reverse proxy, configure `server.forward-headers-strategy` so rate limiting sees the real client IP.

## Possible next steps

Authentication and per-user links, update/delete with cache invalidation, Redis-buffered click batching,
a token-bucket limiter, and referrer / geo analytics.
