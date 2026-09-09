# ==============================================================================
# RestaurantHub — Production Multi-Stage Dockerfile
# Serves both the compiled Angular production frontend and Spring Boot API
# from a single container and origin on Render Web Service.
# ==============================================================================

# ------------------------------------------------------------------------------
# STAGE 1: Compile Angular Production Bundle
# ------------------------------------------------------------------------------
FROM node:22-alpine AS frontend-builder
WORKDIR /app

# Install dependencies using package-lock.json for reproducible builds
COPY package.json package-lock.json ./
RUN npm ci

# Copy Angular workspace configuration and application source
COPY angular.json tsconfig.json tsconfig.app.json ./
COPY public/ ./public/
COPY src/ ./src/

# Compile production bundle into dist/restaurant-hub/browser
RUN npm run build

# ------------------------------------------------------------------------------
# STAGE 2: Build Executable Spring Boot JAR with Embedded Angular Bundle
# ------------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21-alpine AS backend-builder
WORKDIR /build

# Copy Maven project definition for dependency caching
COPY backend/pom.xml ./backend/
RUN cd backend && mvn dependency:go-offline -B || true

# Copy backend source code
COPY backend/src ./backend/src

# Copy compiled Angular production assets into Spring Boot static classpath resources
COPY --from=frontend-builder /app/dist/restaurant-hub/browser/. ./backend/src/main/resources/static/

# Package executable Spring Boot JAR with embedded frontend static files
RUN cd backend && mvn clean package -DskipTests -B

# ------------------------------------------------------------------------------
# STAGE 3: Production Java 21 JRE Runtime
# ------------------------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine AS runner
WORKDIR /app

# Create dedicated non-privileged system user for container security
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Copy packaged JAR artifact from backend-builder
COPY --from=backend-builder /build/backend/target/*.jar app.jar

# Enforce secure file ownership
RUN chown -R appuser:appgroup /app

USER appuser

# Expose HTTP port (default 8080, overridden by Render's $PORT at runtime)
EXPOSE 8080

# Production environment defaults
ENV PORT=8080
ENV SPRING_PROFILES_ACTIVE=prod

# Launch Spring Boot with optimized container entropy and execution flags
ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
