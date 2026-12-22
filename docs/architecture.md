# RestaurantHub — Architecture

## Product boundary

RestaurantHub is a **single-restaurant** ordering and operations application. It is not currently a multi-tenant restaurant SaaS, a delivery-partner marketplace, or a payment gateway.

- **Customer:** browse the menu, manage a cart and saved delivery addresses, check delivery PIN serviceability, place Cash on Delivery (COD) orders, view order status history, cancel within the allowed state, and reorder available items.
- **Restaurant staff / administrator:** manage menu items and categories, configure restaurant availability and operating rules, manage order fulfillment, upload media, and review sales reports.

## Runtime architecture

The repository is a two-part application during local development and a single-origin application in the documented container deployment.

```text
LOCAL DEVELOPMENT
Browser
  |-- Angular 22 dev server :4200
  |      |-- standalone routed pages, signals, reactive forms
  |      |-- HttpClient + auth error interceptor + XSRF header
  |      '-- /api and /media through proxy.conf.json
  |
  '-- Spring Boot 4.1.1 / Java 21 :8080
         |-- REST controllers and request DTO validation
         |-- domain services and business rules
         |-- Spring Security session + CSRF + role authorization
         |-- Spring Data JPA / Hibernate
         '-- Flyway-managed MySQL-compatible database

CONTAINER DEPLOYMENT
Browser
  |
  '-- Render Web Service (Docker, one origin)
         |-- Angular production assets embedded in Spring Boot static resources
         |-- /api/v1/** REST endpoints
         |-- /media/** media delivery
         |-- TiDB Cloud (MySQL-compatible data store)
         '-- Cloudinary (persistent uploaded media)
```

The container deployment described above is the current non-AWS hosted option. The project remains runnable locally without Render or Cloudinary; local development uses a local MySQL-compatible database and local media storage.

## Backend responsibilities

The backend is organized by business domain rather than one large controller:

| Domain | Responsibility |
| --- | --- |
| `auth`, `user` | Registration, login, server-side session, roles, current-user identity |
| `food`, `category` | Public menu reads and administrator catalog/category management |
| `order` | Order creation, server-side price calculation, delivery snapshots, customer history, reorder and cancellation rules |
| `admin` | Admin fulfillment operations, notes, dashboard metrics and sales reports |
| `address` | Customer-owned saved delivery addresses |
| `serviceability` | PIN-code checks, opening hours and restaurant availability |
| `settings` | Restaurant-level branding and operating settings |
| `media` | Local and Cloudinary storage implementations behind a storage abstraction |
| `common`, `config` | Error response handling, security, CORS, date/time and API documentation configuration |

Controllers accept/return API DTOs. Services enforce business rules and transactional boundaries. JPA repositories persist entities. Hibernate schema mutation is disabled; Flyway is the schema migration authority.

## Important request and data flows

### Authentication and CSRF

1. Angular initializes the session by calling the authentication endpoints.
2. Spring Security authenticates credentials and stores the security context in the server-side HTTP session.
3. The browser receives the `JSESSIONID` cookie; it is HttpOnly.
4. The CSRF endpoint issues an `XSRF-TOKEN` cookie readable by Angular.
5. Angular HttpClient sends the `X-XSRF-TOKEN` header on state-changing requests.
6. Route guards improve navigation UX, but backend Spring Security authorization is the actual security boundary.

### Order creation

1. The customer submits item identifiers, quantities and delivery information.
2. The backend reloads menu records and calculates monetary values; client-submitted totals are not trusted.
3. Restaurant availability, order acceptance, serviceability and order rules are checked server-side.
4. The order and its item / delivery snapshots are persisted in a transaction.
5. A status history record provides an auditable order lifecycle.

### Fulfillment and concurrency

The order state manager controls allowed transitions. Customer cancellation is restricted to the confirmed state; administrator cancellation follows its own rules. Order versioning provides optimistic concurrency protection against conflicting updates. The current application exposes status history, not push-based live updates; customers refresh/load order data through the HTTP API.

### Media

The admin media endpoint validates upload type and size before using the configured media storage provider. Local storage is appropriate for development. A hosted instance with an ephemeral filesystem must use persistent storage such as Cloudinary or a provider disk; the current Render configuration uses Cloudinary.

## Data and migration policy

- MySQL 8-compatible databases are used for local development; the deployed environment uses TiDB Cloud.
- Flyway migrations are versioned under `backend/src/main/resources/db/migration` (current repository: V1–V13).
- `spring.jpa.hibernate.ddl-auto=validate` validates mappings and does not mutate schema.
- Do not edit an already-applied migration. Add a new forward-only migration for schema/data changes.
- Back up production data before any migration that changes production data. Verify both the Flyway history row and the intended resulting records after deployment.

## Security boundaries

- Passwords are stored as BCrypt hashes, not plaintext.
- Customer order/address access must be ownership-scoped on the server.
- Admin operations require the ADMIN role on the backend.
- Mutating browser requests require CSRF validation.
- Production database and Cloudinary credentials are environment-provided secrets; do not commit them or include them in screenshots/log excerpts.
- Production API documentation is disabled by default.
- The Angular route guards are not a replacement for backend authorization.

## Reliability and operational limits

- The order creation and state-transition paths are transactional and have tests for business rules and concurrency.
- The app currently has no distributed cache, queue, scheduled notification delivery, WebSocket/SSE push channel, or delivery-driver subsystem.
- A free hosted application instance may cold-start or sleep; cold-start latency should be explained during a portfolio demo.
- Hosted database availability, backup/restore retention, Cloudinary quota and Render instance limits are external service constraints and should be documented rather than presented as application guarantees.

## Local development topology

See the root README for prerequisites and startup commands. Keep backend and frontend in separate terminals during development. The frontend dev server proxies API/media requests to the local Spring Boot service. Local database credentials belong in the gitignored `backend/application-local.properties` file; never copy production secrets into it or commit it.

## Architecture decisions worth discussing in an interview

1. **Why session cookies instead of JWT?** Same-origin Angular + Spring Boot makes server-side sessions straightforward; HttpOnly cookies reduce token exposure, while CSRF is explicitly handled.
2. **Why calculate order totals on the server?** The browser is untrusted. Prices, availability, delivery fees and restaurant rules must be reloaded and validated before an order is persisted.
3. **Why snapshot order data?** Historical orders must preserve the ordered item names/prices and delivery details even if the menu or customer address changes later.
4. **Why optimistic locking?** Two staff members can act on the same order; version checks prevent silent lost updates.
5. **Why Flyway plus Hibernate validate?** Migrations are reviewable and repeatable, while ORM validation detects mapping/schema drift without silently altering production tables.
