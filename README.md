# GroupBuy Cars

Group car-buying platform: customers form purchase groups, verified dealers compete with quotations.

**Stack:** Spring Boot 3 (Java 21), PostgreSQL (pgvector image), Flyway, JWT + RBAC · React + Vite (Day 4) · FastAPI ML service (Day 6).

## Run (Day 1)

```bash
docker compose up -d                  # Postgres on :5432
cd backend && mvn spring-boot:run     # API on :8080
```

- Swagger UI: http://localhost:8080/swagger-ui.html
- Dev admin: `admin@groupbuy.local` / `Admin@12345` (override with `ADMIN_EMAIL` / `ADMIN_PASSWORD`)
- Smoke test: `bash docs/day1-smoke-test.sh`

## Status

- [x] Day 1: schema, auth + roles, catalog
- [ ] Day 2: groups + state machine, dealer registration + admin approval
- [ ] Day 3: quotations + comparison API
- [ ] Day 4-5: React frontend
- [ ] Day 6: ML service (parser + fairness scoring)
- [ ] Day 7: Docker, README, demo

**Next task:** Day 2, group create/join/leave endpoints.

## Notes

- Catalog prices in `V2__seed_catalog.sql` are rough placeholders, not official figures.
- ML evaluation data will be synthetic and labelled as such.
