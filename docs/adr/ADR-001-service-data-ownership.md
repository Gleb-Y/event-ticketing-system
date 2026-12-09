# ADR-001: Service data ownership

- Status: Accepted (required by the assignment)
- Decision owners: Team

## Context

The system has independently deployable business services, and the assignment prohibits services from reading another service's tables.

## Decision

Each business service owns its PostgreSQL database (or isolated schema with its own user), migrations, and data access. Schema changes and seed data are managed by that service's Flyway migrations.

## Consequences

Services cannot rely on another service's database tables. Cross-service queries use an agreed synchronous API; state changes use Kafka events.

