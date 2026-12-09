# Event Ticketing System

Initial repository scaffold for the university Spring Backend Framework group project. The root Maven reactor and module POMs are configured for Java 21 and Spring Boot 3.5.x.

The application modules are still scaffolds; business APIs, database migrations, and demo data are not implemented yet. Docker Compose starts the services with PostgreSQL, Kafka, and Prometheus. The profile files contain connection templates only.

See [docs/structure.md](docs/structure.md) for the planned layout and [TEAM.md](TEAM.md) for service and cross-cutting ownership. Keep real credentials out of Git; use `.env.example` only as a template for local configuration.

See [docs/work-plan.md](docs/work-plan.md) for the owner-by-owner task plan and acceptance checklist.

## Local infrastructure

Copy `.env.example` to `.env`, replace the local placeholder passwords and JWT key, then run:

```shell
docker compose up --build
```

The gateway is available at `http://localhost:8080`, its aggregated Swagger UI at `http://localhost:8080/swagger-ui.html`, and Prometheus at `http://localhost:9090`. Application endpoints may remain unavailable until their service implementations are completed. Stop the stack with `docker compose down`.