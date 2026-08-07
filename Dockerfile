# ---------- Stage 1: build the Angular UI ----------
FROM node:20-alpine AS ui-build

WORKDIR /workspace/ui

# Copy manifests first so npm layers are cached while only sources change.
# npm ci installs the exact tree in package-lock.json, keeping builds reproducible.
COPY evm-tracker-ui/package.json evm-tracker-ui/package-lock.json ./
RUN npm ci

COPY evm-tracker-ui/ ./
RUN npm run build


# ---------- Stage 2: build the Spring Boot API ----------
FROM maven:3.9-eclipse-temurin-21 AS api-build

WORKDIR /workspace/api

# Resolve dependencies offline before sources are copied to keep this layer cached.
COPY evm-tracker-api/pom.xml ./
RUN mvn -B dependency:go-offline

COPY evm-tracker-api/src ./src

# The single-container strategy: Angular assets are served by Spring Boot from /static.
COPY --from=ui-build /workspace/ui/dist/evm-tracker-ui/browser/ ./src/main/resources/static/

RUN mvn -B clean package -DskipTests


# ---------- Stage 3: runtime ----------
FROM eclipse-temurin:21-jre-alpine AS runtime

# Running as a non-root user limits the blast radius of a container escape.
RUN addgroup -S evmtracker && adduser -S evmtracker -G evmtracker

WORKDIR /app

COPY --from=api-build /workspace/api/target/evm-tracker-api.jar ./application.jar

USER evmtracker

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/application.jar"]
