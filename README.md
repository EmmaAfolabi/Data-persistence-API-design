# Profile Intelligence Service

A highly concurrent Java Spring Boot JSON API that aggregates external profile data from Genderize, Agify, and Nationalize into a unified intelligence result with caching and idempotency mechanisms strictly enforcing ISO standards and HTTP codes.

## Features
- Concurrently queries multiple upstream APIs for fast aggregated results.
- Safely processes error edges (e.g., null values, partial missing data).
- Robust Idempotency configuration ensuring single-name profiles.
- Endpoints allow deep case-insensitive querying by attributes.
- UUIDv7 identifiers and ISO-8601 strict UTC formatting.

## API Specification

**1. Create a profile**
`POST /api/profiles`
```json
{ "name": "valarie" }
```

**2. List profiles with Query Filtering**
`GET /api/profiles?gender=female&age_group=adult`

**3. Lookup by ID**
`GET /api/profiles/{id}`

**4. Delete**
`DELETE /api/profiles/{id}`

## Tech Stack
- Java 25 / Spring Boot 3
- H2 In-Memory Database (JPA / Hibernate)
- Containerized for rapid Railway deployment.
