# RestaurantHub — Free Staging Deployment Guide
**Render + TiDB Cloud Starter + Cloudinary**

This guide documents the current non-AWS hosted topology for **RestaurantHub**. Provider free tiers, quotas, pricing, and availability can change; verify current limits in each provider dashboard before relying on a free tier.

---

## 1. Staging Architecture Overview

```
Browser (Customer / Admin)
        │
        ▼  HTTPS (Automatic TLS via Render)
┌─────────────────────────────────────────────────────────────┐
│             Single Render Web Service (Docker)              │
│         https://restaurant-hub-wx6m.onrender.com             │
│                                                             │
│   Frontend Routes:          Backend API & Endpoints:        │
│   GET /                     GET  /api/v1/health             │
│   GET /menu                 GET  /api/v1/foods              │
│   GET /about                GET  /api/v1/categories         │
│   GET /orders               POST /api/v1/auth/login         │
│   GET /admin                POST /api/v1/orders             │
│   GET /admin/orders         POST /api/v1/admin/media/images │
│   (SPA PathResourceResolver)                                │
│              │                               │              │
│              │ (same-origin /api/v1 calls)   │              │
│              └───────────────────────────────┘              │
└──────────────────────────────┬──────────────────────────────┘
                               │
               ┌───────────────┴───────────────┐
               ▼                               ▼
    ┌──────────────────────┐        ┌──────────────────────┐
    │  TiDB Cloud Starter  │        │   Cloudinary Media   │
    │  (Serverless MySQL)  │        │      (Image CDN)     │
    │  Flyway V1–V13 migrations    │        │  Persistent Storage  │
    └──────────────────────┘        └──────────────────────┘
```

### Why One Render Web Service?
1. **Single Origin**: Both Angular production static assets and the Spring Boot REST API are served on the same domain and port.
2. **Zero CORS Complexity**: The Angular frontend calls relative `/api/v1/...` paths. No cross-origin headers, complex preflight handshakes, or wildcard CORS are needed.
3. **Session & Anti-CSRF Alignment**: Standard HttpOnly `JSESSIONID` cookies and Angular `XSRF-TOKEN` / `X-XSRF-TOKEN` headers work seamlessly without cross-site third-party cookie restrictions.
4. **Cost Efficiency**: Fits completely within the free tier quota of a single Render Web Service instance.

---

## 2. Free Tier Realities & Caveats

> [!WARNING]
> **Ephemeral Filesystem on Render**:
> The free Render Web Service container filesystem is non-persistent and ephemeral. Any files written to local disk (e.g., `./uploads`) are permanently wiped whenever the service restarts, redeploys, or wakes from idle.
> 
> **Action**: You must configure `MEDIA_PROVIDER=cloudinary` in Render environment variables for uploaded images (food items, restaurant logos, hero banners) to persist. `MEDIA_PROVIDER=local` is strictly for local workstation development.

> [!NOTE]
> **Idle Sleep Behavior**:
> Free Render instances spin down after 15 minutes of inactivity. When a new visitor hits the URL, Render triggers a cold start, which typically takes 30 to 60 seconds for Java 21 Spring Boot to boot.

> [!NOTE]
> **Automatic HTTPS**:
> Render automatically provisions and renews valid TLS certificates for your `*.onrender.com` subdomain. Spring Boot is configured with `server.forward-headers-strategy=framework` to recognize forwarded HTTPS termination from Render's edge reverse proxy.

---

## 3. Cloud Provider Setup (Prerequisites)

### Step A: TiDB Cloud Starter (Free Serverless MySQL)
1. Sign in to [TiDB Cloud](https://tidbcloud.com/).
2. Click **Create Cluster** and select **Serverless (Free Tier)**.
3. Choose an available TiDB Cloud region close to the application and intended users. The database provider may use third-party cloud infrastructure; this project does not require you to provision or deploy application resources on AWS.
4. Click **Connect** → Choose **Java (JDBC)**.
5. TiDB will provide:
   - Host (use the exact hostname shown by the TiDB Cloud connection dialog)
   - Port (default `4000`)
   - Database name (e.g., `test` or create `restaurant_hub`)
   - Username (e.g., `xxxxxx.root`)
   - Password
6. Format your JDBC URL with TLS encryption parameters:
   ```
   jdbc:mysql://<tidb-host>:4000/<database-name>?sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3&serverTimezone=UTC
   ```

### Step B: Cloudinary (Free Image Storage)
1. Sign in to [Cloudinary](https://cloudinary.com/) (free tier includes 25 GB monthly bandwidth and transformations).
2. Open your Cloudinary **Dashboard** (Product Environment Details).
3. Note the following values:
   - **Cloud Name**
   - **API Key**
   - **API Secret**
4. All images uploaded by the admin will be transmitted securely over HTTPS to Cloudinary and served via Cloudinary's fast global CDN.

---

## 4. Render Web Service Deployment Steps

1. Push the repository to your GitHub account (main branch).
2. Log in to [Render Dashboard](https://dashboard.render.com/).
3. Click **New +** → Select **Web Service**.
4. Connect your GitHub repository (`restaurant-hub`).
5. Configure the Web Service settings:
   - **Name**: `restaurant-hub` (or desired service name)
   - **Region**: Nearest to your users / database
   - **Branch**: `main`
   - **Language**: `Docker`
   - **Dockerfile Path**: `./Dockerfile` (default)
   - **Docker Context**: `.` (default repository root)
   - **Instance Type**: `Free`
6. Under **Health Check Path**:
   - Set to `/api/v1/health`
7. Under **Environment Variables**, add the variables listed in the checklist below.
8. Click **Deploy Web Service**.
9. Render will execute the multi-stage Docker build:
   - Stage 1 compiles Angular frontend into production static files.
   - Stage 2 packages the Spring Boot JAR with the frontend assets embedded into `BOOT-INF/classes/static/`.
   - Stage 3 boots the lightweight Java 21 JRE container.
10. Flyway applies any pending versioned migrations, currently through `V13`, against the configured TiDB database during application startup. Back up production data before deploying a new migration and verify its history row and resulting data.

---

## 5. Environment Variable Checklist

Configure these environment variables in your Render Web Service dashboard (**Environment** tab). Use exact names as recognized by Spring Boot:

| Variable Name | Required | Recommended Staging Value / Description |
| :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Yes | `prod` |
| `DB_URL` | Yes | `jdbc:mysql://<tidb-host>:4000/<db>?sslMode=VERIFY_IDENTITY&enabledTLSProtocols=TLSv1.2,TLSv1.3&serverTimezone=UTC` |
| `DB_USERNAME` | Yes | TiDB Cloud username (e.g., `xxxxxx.root`) |
| `DB_PASSWORD` | Yes | TiDB Cloud password (keep secret) |
| `MEDIA_PROVIDER` | Yes | `cloudinary` |
| `CLOUDINARY_CLOUD_NAME` | Yes | Your Cloudinary Cloud Name |
| `CLOUDINARY_API_KEY` | Yes | Your Cloudinary API Key |
| `CLOUDINARY_API_SECRET` | Yes | Your Cloudinary API Secret |
| `APP_API_DOCS_ENABLED` | Optional | `false` (default: disables Swagger UI in staging; set `true` if public portfolio demo of API docs is desired) |
| `CORS_ALLOWED_ORIGINS` | Optional | Leave empty (single-origin deployment does not require CORS) |
| `SESSION_TIMEOUT` | Optional | `30m` (default: 30 minutes) |

> [!CAUTION]
> Never commit real database passwords or Cloudinary secrets to Git. Always inject them through Render's dashboard environment variable settings.

---

## 6. Post-Deployment Verification Checklist

Once Render reports **Service is live**, verify the following endpoints:

1. **Health Check**:
   - Current service: `https://restaurant-hub-wx6m.onrender.com/api/v1/health`
   - For a new service, replace the host with its assigned Render URL.
   - Expected: `{"status":"UP","application":"RestaurantHub API"}`
2. **Frontend Landing Page**:
   - Visit: `https://<your-service>.onrender.com/`
   - Expected: RestaurantHub customer home page renders with header, hero banner, categories, and footer.
3. **SPA Client-Side Route Fallback**:
   - Visit directly: `https://<your-service>.onrender.com/menu`
   - Expected: Menu page renders with dishes; no 404 error.
   - Visit directly: `https://<your-service>.onrender.com/about`
   - Expected: About page renders.
4. **API Nonexistent Route Guard**:
   - Visit: `https://<your-service>.onrender.com/api/v1/nonexistent`
   - Expected: HTTP 401/404 JSON response; never returns Angular HTML.
5. **Admin Operations & Media Upload**:
   - Log in as Admin at `/login`.
   - Navigate to `/admin/settings` or `/admin/menu`.
   - Upload a food item image or logo.
   - Verify image uploads to Cloudinary and renders with HTTPS URL.
