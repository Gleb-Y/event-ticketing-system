# Payment service

**Owner:** Elzhan  
**Context:** Simulated payments. `Booking Service` sends `PaymentRequested`; this service persists the payment and publishes `PaymentSucceeded` or `PaymentDeclined`. It never changes Booking data directly.

## Payment API

Business endpoints are exposed through the Gateway at `http://localhost:8080` and require a JWT. Payment records are created only from Kafka events; the REST API is read-only. Service Actuator health endpoints are internal to the Compose network; Prometheus scrapes the metrics endpoint directly.

| Method and path | Description |
|---|---|
| `GET /api/v1/payments?page=0&size=20&status=SUCCEEDED&currency=USD` | Search payments with pagination and optional filters |
| `GET /api/v1/payments/{paymentId}` | Get a payment |
| `GET /api/v1/payments/by-booking/{bookingId}` | Get a payment by booking |
| `GET /api/v1/payments/{paymentId}/transactions` | Get transaction history |
| `GET /api/v1/payments/{paymentId}/status` | Get payment status |
| `GET /api/v1/payments/failed?page=0&size=20` | List declined payments; ADMIN only |

Statuses are `SUCCEEDED` and `DECLINED`. The `failed` list is paginated. Pagination defaults to 20 items and is capped at 100.

## Local demo behavior

The simulator approves payment tokens by default. The `tok_declined` token (overridable with `PAYMENT_DECLINED_TOKEN`) always declines, so the existing Booking saga demonstrates cancellation and seat release. The token is not stored in Payment DB.

Payment Service consumes and produces the existing JSON `EventEnvelope` contracts on `payment-commands` and `payment-results`. A duplicate `PaymentRequested` for the same booking reuses the saved outcome rather than creating another payment transaction. The consumer retries transient failures three times, then publishes the command to `payment-commands.DLT`; malformed/business-invalid commands are sent directly to the DLT.

## Monitoring and logs

Actuator exposes `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`, and `/actuator/prometheus` inside the Compose network. Readiness includes PostgreSQL. Prometheus runs at `http://localhost:9090`; the `payments_processed_total` counter is tagged with the `succeeded` or `declined` outcome.

The Gateway generates a UUID `X-Correlation-Id` when the request does not contain a valid UUID, forwards it to services, and returns it in the response. HTTP filters and Kafka consumers put the same ID into structured JSON logs and preserve it in Kafka envelopes.

## Tests

Payment unit, `@WebMvcTest`, PostgreSQL Testcontainers and Kafka Testcontainers coverage lives in `payment-service/src/test`. Shared Testcontainers snippets and the reusable test pattern are in [Testcontainers examples](../testing/testcontainers-examples.md).

