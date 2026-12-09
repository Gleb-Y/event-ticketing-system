# Team ownership

Each member owns one service end to end and one cross-cutting area. This mapping follows the official assignment roles.

| Member | Owned service | Cross-cutting area |
|---|---|---|
| Kuanysh | identity-service | JWT issuing and validation, gateway authentication, roles, and ownership rules across services |
| Aset | booking-service | Kafka topics and event contracts, business flow and compensation, dead-letter handling |
| Gleb | event-service | Maven parent and common module, gateway routing, Dockerfiles, Docker Compose |
| Elzhan | payment-service | Testcontainers setup, Actuator and Prometheus metrics, structured logging format |

The gateway authentication filter belongs to Kuanysh's security area; gateway routing/platform configuration belongs to Gleb's platform area.

Team members are expected to own their service end to end, review at least one pull request from every other member, and use feature branches and pull requests with another member's approval.
