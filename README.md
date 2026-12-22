# RestaurantHub

**RestaurantHub** is a single-restaurant online ordering and operations platform for independent restaurants and small food businesses. Customers can browse a live menu, place Cash on Delivery orders, and review order progress; restaurant staff can manage the menu, operating rules, fulfillment workflow, and sales reports from an admin portal.

> **Payment in the current release**: **Cash on Delivery (COD)** only. Online payment collection is not implemented.

---

## 📌 Project Overview

RestaurantHub bridges the gap between customer-facing food discovery and back-of-house restaurant fulfillment:
- **For Customers**: A storefront to browse and filter the menu, check delivery PIN serviceability, place Cash on Delivery orders, save delivery addresses, review order status history, and reorder available dishes at current catalog prices.
- **For Restaurant Staff**: An admin suite for menu and category management, operating hours, order acceptance controls, order fulfillment transitions with optimistic locking, and sales reports with top-selling item analytics.

---

## 🌟 Main Features

### 🛒 Customer Experience
- **Interactive Menu & Categories**: Filterable dishes by vegetarian/non-vegetarian preferences, categories, and popularity flags.
- **Cart & Server-Authoritative Totals**: Client-side cart persistence paired with strict server-side recalculation of line items, taxes, and delivery fees.
- **Serviceable PIN Validation**: Real-time validation of delivery postal codes against restaurant-defined serviceable zones.
- **Saved Customer Addresses**: Multi-address management (Home, Work, Other) with default address selection and ownership checks.
- **Immutable Delivery Snapshots**: Every order locks in recipient details, delivery instructions, and item prices at the exact moment of order placement.
- **Order Status History**: Human-readable order identifiers with a timestamped status audit history surfaced in the customer order experience.
- **Safe Reorder**: Instantly reorders previous orders while dynamically validating item availability and current menu prices.
- **Customer Cancellation Workflow**: Self-service cancellation permitted while orders are in `CONFIRMED` state; automatically locked once the kitchen starts `PREPARING`.

### 🛡️ Administrative Operations
- **Fulfillment State Machine**: Controlled status progression: `CONFIRMED` &rarr; `PREPARING` &rarr; `READY` &rarr; `OUT_FOR_DELIVERY` &rarr; `DELIVERED`.
- **Admin Order Controls & Notes**: Staff can record internal prep notes and cancel orders with mandatory audit reasons.
- **Optimistic Concurrency Control**: Hibernate `@Version` locking prevents race conditions and data overwrites during simultaneous order updates.
- **Catalog Management**: Full CRUD for food dishes and categories with automatic slug generation, image uploads, and active state toggling.
- **Restaurant Operational Settings**: Configuration for branding (logos, hero banners, theme colors), operating hours, weekly schedules, minimum order amounts, and free delivery thresholds.
- **Emergency Ordering Override**: Single-click master toggle to pause or resume incoming orders immediately.
- **Sales Reports & Analytics**: Daily sales aggregations, revenue tracking, and top-selling dishes computed directly via optimized database queries.

---

## 🏗️ Architecture

RestaurantHub employs a clean, layered architecture designed for security, observability, and containerized deployment:

```
[ Angular 22 Client (SPA) ]
           │  HTTPS / Cookie (JSESSIONID) + Header (X-XSRF-TOKEN)
           ▼
[ Spring Boot 4 Application Layer ]
   ├── Security Filter Chain (Headers, CORS, SPA CSRF, SessionManagement)
   ├── REST Controllers (/api/v1/auth, /orders, /menu, /admin/*)
   ├── Domain Services (Order, StatusManager, Serviceability, Analytics)
   ├── Bean Validation & Business Invariant Rules
   └── Global Exception Handler (Sanitized RFC-7807 JSON Responses)
           │
           ▼
[ Spring Data JPA / Hibernate 7 ] (ddl-auto=validate)
           │
           ▼
[ MySQL-compatible Database ] (Schema managed by Flyway Migrations V1–V13)
```

- **Single-Origin Deployment**: In production, the compiled Angular assets are embedded directly into Spring Boot static resources, served from the same origin to eliminate cross-origin complexity while preserving enterprise security.
- **Storage Decoupling**: Pluggable media storage layer supporting zero-config local filesystem storage (`LOCAL`) and cloud storage (`CLOUDINARY`).

---

## 💻 Technology Stack

### Backend
- **Framework**: Spring Boot 4.1.1 (Java 21 LTS)
- **Security**: Spring Security (server-side HttpSession authentication, BCrypt password hashing, SPA CSRF protection, role-based authorization, and HTTP security headers)
- **Persistence**: Spring Data JPA, Hibernate 7
- **Database**: MySQL 8.0+
- **Database Migrations**: Flyway (13 versioned migrations)
- **API Documentation**: SpringDoc OpenAPI 3.0 / Swagger UI
- **Testing**: JUnit 5, Mockito, Spring Boot Test, MockMvc (333 tests passed in the latest recorded local run; rerun before claiming current status)

### Frontend
- **Framework**: Angular 22 (Standalone Components, Signals, Reactive Forms)
- **Styling**: SCSS, Responsive Mobile-First Design
- **HTTP Client**: Angular `HttpClient` using the fetch backend, XSRF configuration, and an authentication error interceptor
- **Testing**: Vitest, JSDOM (286 tests passed in the latest recorded local run; rerun before claiming current status)

---

## 🔒 Security Highlights

1. **Session & Cookie Hardening**:
   - Authentication persisted via server-side `HttpSession` with `HttpOnly` cookie protection.
   - Dynamic `Secure` flag configuration (automatically active on HTTPS, permitted on localhost HTTP for friction-free development).
   - `SameSite=Lax` cookie attribute on both session and CSRF tokens.
2. **SPA Anti-CSRF Defense**:
   - Official Spring Security Single-Page Application CSRF implementation with `XorCsrfTokenRequestAttributeHandler`.
   - `XSRF-TOKEN` cookie validated against incoming `X-XSRF-TOKEN` header on all mutating HTTP verbs (`POST`, `PUT`, `PATCH`, `DELETE`).
3. **HTTP Security Headers**:
   - `X-Content-Type-Options: nosniff`
   - `X-Frame-Options: DENY`
   - `Referrer-Policy: strict-origin-when-cross-origin`
   - `Permissions-Policy: camera=(), microphone=(), geolocation=()`
   - Content Security Policy (CSP) tailored for Angular runtime, Google Fonts, and image delivery.
4. **Data Sanitization & Error Handling**:
   - `server.error.include-stacktrace=never`: Zero stack traces, SQL errors, or filesystem paths exposed to API clients.
   - Centralized `GlobalExceptionHandler` mapping domain exceptions to structured JSON errors.
5. **Customer Resource Isolation**:
   - All customer address and order mutations verify database ownership (`findByIdAndUserId`) to prevent Insecure Direct Object References (IDOR).
6. **Media Upload Hardening**:
   - Admin-only image upload endpoint enforcing 5 MB file size limit, extension allowlists (`.jpg`, `.jpeg`, `.png`, `.webp`), MIME type verification, and file magic bytes inspection.

---

## 🗄️ Database Migrations (Flyway)

Database schema and seed data are strictly managed through versioned Flyway migrations (`V1` through `V13`):

| Migration | Description |
| :--- | :--- |
| `V1__init_schema.sql` | Initial database tables: `users`, `categories`, `foods`, `orders`, `order_items` |
| `V2__seed_categories_and_food.sql` | Seed restaurant menu categories and popular food items |
| `V3__order_delivery_snapshots.sql` | Immutable recipient and delivery address snapshot fields on orders |
| `V4__serviceable_pincodes.sql` | Serviceable PIN codes table and initial postal codes |
| `V5__operating_hours.sql` | Weekly restaurant operating schedule and day-wise hours |
| `V6__restaurant_settings.sql` | Branding, contact details, currency, order rules, and override toggles |
| `V7__order_status_history.sql` | Audit trail history table for order status transitions and actor tracking |
| `V8__add_order_optimistic_locking.sql` | Hibernate optimistic locking version column on orders |
| `V9__customer_saved_addresses.sql` | Customer saved address book table with default flags |
| `V10__add_order_audit_indexes.sql` | Performance indexes for order lookups, user filters, and status queries |
| `V11__add_address_indexes.sql` | Performance indexes for customer address management |
| `V12__add_reporting_indexes.sql` | Dedicated composite indexes for admin sales reports and top-selling analytics |
| `V13__cleanup_test_categories_and_reassign_menu_items.sql` | Deactivates the test category and reassigns the two affected menu items to Starters |

> ⚠️ Migrations `V1`–`V12` are baseline migrations and are never modified in place.

---

## 🔄 Core Workflows

### 🍽️ Customer Ordering Workflow
```
Register / Login ──► Browse Menu ──► Add to Cart ──► Select/Add Address
                                                             │
Order Success ◄── Place COD Order ◄── Validate PIN Serviceability
     │
     ├── Track Order Timeline (CONFIRMED ──► PREPARING ──► READY ──► DELIVERED)
     ├── Cancel Order (Allowed ONLY while in CONFIRMED status)
     └── 1-Click Reorder (Validates current catalog prices & dish availability)
```

### 👨‍🍳 Admin Fulfillment Workflow
```
Login (ROLE_ADMIN) ──► Admin Dashboard ──► View Pending Orders
                                                   │
Order Completed ◄── Mark Delivered ◄── Out for Delivery ◄── Mark Ready ◄── Start Prep
                                                                                │
                                                                   (Optional Cancel with Reason)
```

---

## 🚀 Local Development Setup

### 1. Prerequisites
- **Java 21 LTS** JDK
- **Node.js 22 LTS** and npm 11 (use the version pinned in `package.json` where possible)
- **MySQL 8.0+** running on `localhost:3306`

### 2. Configure Local Database Credentials
Create a private `backend/application-local.properties` file (gitignored):
```properties
spring.datasource.url=jdbc:mysql://localhost:3306/restaurant_hub?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
spring.datasource.username=your_mysql_username
spring.datasource.password=your_mysql_password
```

### 3. Run Backend (Spring Boot)
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```
- API Base URL: `http://localhost:8080/api/v1`
- Swagger UI Documentation: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON Spec: `http://localhost:8080/v3/api-docs`

### 4. Run Frontend (Angular)
In a separate terminal:
```powershell
npm ci
npm start
```
- Customer Storefront: `http://localhost:4200/`
- Admin Operations Portal: `http://localhost:4200/admin`

---

## 🧪 Testing Commands

```powershell
# Run backend test suite (333 unit & integration tests; update this count after each verified run)
cd backend
.\mvnw.cmd test

# Run frontend test suite (286 Vitest unit tests; update this count after each verified run)
cd ..
npm test -- --watch=false
```

---

## 📦 Production Build Command

```powershell
# 1. Compile Angular production bundle
npm run build

# 2. Package executable Spring Boot JAR with embedded frontend
cd backend
.\mvnw.cmd clean package -DskipTests
# Resulting JAR: backend/target/backend-0.0.1-SNAPSHOT.jar
```

---

## ⚙️ Environment Variables Reference

When deploying to production (for example, Render or a self-managed VPS), provide the following environment variables. AWS is not required:

| Variable | Required | Default | Description |
| :--- | :---: | :---: | :--- |
| `SPRING_PROFILES_ACTIVE` | Yes | `prod` | Spring active profile (`prod` enables HTTPS session cookies, schema validation, and quiet logging) |
| `PORT` | No | `8080` | HTTP server port |
| `DB_URL` | Yes | — | JDBC connection string (e.g., `jdbc:mysql://db-host:3306/restaurant_hub?useSSL=true`) |
| `DB_USERNAME` | Yes | — | Production database username |
| `DB_PASSWORD` | Yes | — | Production database password |
| `SESSION_TIMEOUT` | No | `30m` | Session expiration duration |
| `CORS_ALLOWED_ORIGINS` | No | *(empty)* | Allowed origins (leave empty when frontend & backend share origin) |
| `MEDIA_PROVIDER` | No | `local` | Media storage provider (`local` or `cloudinary`) |
| `MEDIA_LOCAL_ROOT` | No | `uploads` | Persistent directory path for local uploads |
| `CLOUDINARY_CLOUD_NAME` | No | — | Required only if `MEDIA_PROVIDER=cloudinary` |
| `CLOUDINARY_API_KEY` | No | — | Required only if `MEDIA_PROVIDER=cloudinary` |
| `CLOUDINARY_API_SECRET` | No | — | Required only if `MEDIA_PROVIDER=cloudinary` |
| `APP_API_DOCS_ENABLED` | No | `false` | Enable Swagger UI in production |

---

## 📂 Project Structure

```
restaurant-hub/
├── .env.example                     # Environment variable template with placeholders
├── Dockerfile                       # Multi-stage production container build definition
├── docs/
│   ├── api.md                       # REST API endpoint reference
│   ├── FINAL_SMOKE_TEST.md          # End-to-end smoke test runbook
│   ├── FREE_STAGING_DEPLOYMENT.md   # Deployment guide for Render + TiDB + Cloudinary
│   ├── PRODUCTION_CONFIGURATION.md  # Production hardening and environment guide
│   └── RELEASE.md                   # Packaging and release verification guide
├── backend/
│   ├── src/main/java/com/restauranthub/
│   │   ├── address/                 # Saved addresses entity, repository, service, controller
│   │   ├── admin/                   # Admin order management, media, and analytics
│   │   ├── auth/                    # Customer authentication, sessions, and UserDetailsService
│   │   ├── category/                # Menu category domain and endpoints
│   │   ├── common/exception/        # GlobalExceptionHandler and standardized ErrorResponse
│   │   ├── config/                  # SecurityConfig, WebMvcConfig, OpenApiConfig
│   │   ├── food/                    # Menu food items entity, service, controller
│   │   ├── media/                   # Storage abstraction (Local & Cloudinary)
│   │   ├── order/                   # Orders, OrderStatusManager, delivery snapshots
│   │   ├── serviceability/          # PIN codes, operating hours, restaurant availability
│   │   ├── settings/                # Operational settings and restaurant branding
│   │   └── user/                    # User entity and role definitions
│   └── src/main/resources/
│       ├── application.properties   # Shared baseline configuration
│       ├── application-dev.properties # Local development profile
│       ├── application-prod.properties # Hardened production profile
│       └── db/migration/            # Flyway versioned migrations (V1 to V13)
│   └── architecture.md              # System boundaries and request/data flows
└── src/app/
    ├── core/                        # Guards, interceptors, layouts, global services
    ├── features/
    │   ├── admin/                   # Admin orders, menu, categories, settings, dashboard
    │   ├── auth/                    # Login, registration pages
    │   ├── cart/                    # Shopping cart page
    │   ├── checkout/                # Checkout and order confirmation
    │   ├── menu/                    # Food catalog browsing and category filters
    │   ├── orders/                  # Customer order history and status timeline
    │   └── profile/                 # Customer profile and saved addresses
    └── shared/                      # Reusable UI components (cards, navbar, footer)
```

---

## 🎬 Recruiter Demo Guide

Use a dedicated local or staging database with sample menu data and non-production customer/admin accounts. Never share production credentials or real customer data in a public demo.

1. **Customer journey (2–3 min):** browse the menu, use search/category/diet filters, add items to cart, sign in, select a saved delivery address, verify serviceability and place a COD order.
2. **Order lifecycle (2 min):** open customer order history and show the persisted status history. Explain that the current experience uses HTTP refresh/load; it is not a WebSocket live feed.
3. **Restaurant operations (3 min):** sign in with an authorized admin account, locate the new order, advance it through valid fulfillment states, and show the order note/audit information.
4. **Catalog and settings (2 min):** demonstrate a menu/category edit and the restaurant availability or operating-hours controls.
5. **Engineering walkthrough (2 min):** explain server-authoritative pricing, session + CSRF security, Flyway migrations, delivery snapshots, and optimistic locking.

For a recorded demo, capture the customer and admin flows separately. Hide browser password managers, personal email/phone details, database consoles, environment variables, and API secrets. Add real screenshots or a short screen recording only after verifying the final release locally.

## ⚠️ Current Product Boundaries

- Single restaurant configuration; no tenant isolation or multi-outlet management.
- Cash on Delivery only; no online payment gateway is connected.
- Order status history is available, but there is no push-based WebSocket/SSE live tracking.
- No delivery-driver app, driver assignment, or GPS tracking.
- No automated email, SMS, or WhatsApp order notifications.
- No coupon, loyalty, or promotion engine.
- Hosted free-tier cold starts and third-party quotas are infrastructure limitations, not application guarantees.

These are intentionally listed as future product work, not as shipped features.

## 💼 Resume Bullet Points

Use only after rerunning the listed test suites and validating the current branch:

- Built a single-restaurant ordering and operations platform using Angular 22, Java 21, Spring Boot 4, Spring Security, and a MySQL-compatible database, covering customer ordering and admin fulfillment workflows.
- Implemented server-authoritative order pricing, delivery serviceability checks, immutable order/delivery snapshots, and validated order-state transitions with optimistic locking.
- Secured browser authentication with server-side sessions, BCrypt password hashing, role-based access control, and SPA CSRF protection; managed schema changes through versioned Flyway migrations.
- Developed an admin portal for menu/category management, restaurant operating rules, order fulfillment, and database-backed sales reporting; added automated backend and frontend tests.

---

## 🛣️ Current V1.1 Scope & Roadmap

### Included in the current release:
- Customer registration and session authentication
- Menu catalog and category management
- Client-side cart with server-authoritative totals
- Cash on Delivery (COD) order placement
- Immutable recipient and address delivery snapshots
- Serviceable PIN postal code verification
- Weekly restaurant operating hours and active status rules
- Minimum order value and free delivery thresholds
- Emergency "Accepting Orders" toggle
- Customer saved delivery address book
- Safe reorder with live catalog price validation
- Multi-step order status workflow and immutable audit history
- Customer cancellation controls with state validation
- Optimistic concurrency locking on orders
- Administrative dashboard with sales metrics, daily reports, and top-selling dishes

### Planned enhancements (not implemented):
- **Online Payment Gateways**: Integration with Razorpay and Stripe for cards, net banking, and UPI
- **Notifications**: Automated SMS and WhatsApp order confirmation alerts
- **Live Updates**: WebSocket / Server-Sent Events (SSE) for instant kitchen order dispatching
- **Driver Management**: Dedicated delivery partner application and live GPS tracking
- **Loyalty & Promotions**: Discount coupons, promotional codes, and customer rewards points
- **Multi-Outlet Support**: Multi-tenant architecture for restaurant chains with multiple branches
- **Distributed Rate Limiting**: Redis-backed Bucket4j rate limiting for login and order placement endpoints
