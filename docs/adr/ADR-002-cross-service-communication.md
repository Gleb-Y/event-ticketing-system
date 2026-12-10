# ADR-002: Cross-service communication

- Status: Accepted (required by the assignment)
- Decision owners: Team

## Context

The assignment requires synchronous service communication as well as a Kafka-based business process, and specifies that state changes travel through Kafka while direct REST is used only for queries.

## Decision

Use Kafka events for cross-service state changes and REST for inter-service queries. The required synchronous query will use a declarative HTTP interface or `RestClient`, with connect/read timeouts and a Resilience4j circuit breaker with a meaningful fallback.

## Consequences

The concrete query (booking-service → event-service seats), topics, event types, keys, retry/dead-letter behaviour and compensation are recorded in [ADR-003](ADR-003-saga-and-kafka-contracts.md) and [flow.md](../flow.md).

