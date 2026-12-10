# Identity service

**Owner:** Kuanysh
**Context:** Users, organisers, authentication, and roles.

The service registers users, logs them in, issues JWT access tokens, and owns its user data (`users`, `user_roles`).

## Endpoints

| Method and path | Who | Result |
|---|---|---|
| `POST /api/v1/auth/register` | anyone | 201 + `Location`; 409 if the email is taken; role is `USER` or `ORGANISER` |
| `POST /api/v1/auth/login` | anyone | 200 `{accessToken, tokenType, expiresIn}`; 401 for a wrong email or password |
| `GET /api/v1/users/me` | any role | own profile |
| `PATCH /api/v1/users/me` | any role | change `fullName` |
| `GET /api/v1/users?email=&role=&page=&size=` | ADMIN | paged search (email substring, exact role) |
| `GET /api/v1/users/{id}` | ADMIN | one user |

## Token format

HS256, signed with `JWT_SECRET` (at least 32 bytes, the same value for the gateway and every service).

| Claim | Value |
|---|---|
| `sub` | user id (UUID) |
| `roles` | array: `["USER"]`, `["ORGANISER"]` or `["ADMIN"]` |
| `iat`, `exp` | issue and expiry time; lifetime is `app.jwt.access-token-ttl`, default 1 hour |

There are no refresh tokens: log in again after expiry.

## Roles

| Role | May |
|---|---|
| USER | browse published events and seats; create, view and cancel **own** bookings |
| ORGANISER | browse; create, edit, publish and delete **own** events |
| ADMIN | list users; search all bookings; view and cancel any booking; browse events |

`ADMIN` cannot be chosen at registration; the demo admin comes from seed data.

## Securing a service

1. Depend on `common` and `spring-boot-starter-oauth2-resource-server`; pass `JWT_SECRET` to the container.
2. Add nothing else: `common` already requires a token on every request except health, metrics, API docs and
   `/api/v1/auth/**`, turns `roles` into `ROLE_*` authorities, and enables `@PreAuthorize`.
3. Protect each endpoint and take the user id from the token, never from the request:

```java
@GetMapping("/{id}")
@PreAuthorize("hasAnyRole('USER', 'ADMIN')")
PaymentResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
    UUID userId = UUID.fromString(jwt.getSubject());
    // check that the record belongs to userId, unless the caller is ADMIN
}
```

A missing or invalid token gives 401, a wrong role or someone else's record gives 403.

## Gateway

The gateway rejects missing or invalid tokens before routing, forwards the `Authorization` header unchanged, and
answers CORS for one origin (`CORS_ALLOWED_ORIGIN`, default `http://localhost:3000`).
