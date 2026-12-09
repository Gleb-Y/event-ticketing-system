# Event Ticketing System

Initial repository scaffold for the university Spring Backend Framework group project. The root Maven reactor and module POMs are configured for Java 21 and Spring Boot 3.5.x.

The application modules are not implemented yet. Dockerfiles and `docker-compose.yml` are placeholders; there are no running databases, tables, or Flyway migrations. The profile files contain connection templates only. The Maven modules compile/package when tests are skipped, but a full `mvn verify` needs a test database/Testcontainers setup before it can pass.

See [docs/structure.md](docs/structure.md) for the planned layout and [TEAM.md](TEAM.md) for service and cross-cutting ownership. Keep real credentials out of Git; use `.env.example` only as a template for local configuration.