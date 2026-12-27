# ==========================================
# Stage 1: Build React frontend
# ==========================================

FROM node:22-bookworm-slim AS frontend-build

WORKDIR /app/frontend

COPY frontend/package.json frontend/package-lock.json ./

RUN npm ci

COPY frontend/ ./

ENV NODE_OPTIONS=--openssl-legacy-provider
ENV CI=true

RUN npm run build


# ==========================================
# Stage 2: Build Spring Boot backend
# ==========================================

FROM eclipse-temurin:21-jdk AS backend-build

WORKDIR /app/backend

COPY backend/gradlew ./
COPY backend/gradle ./gradle
COPY backend/build.gradle backend/settings.gradle ./

RUN chmod +x gradlew

COPY backend/src/main ./src/main

# Remove previously compiled frontend assets
RUN rm -rf src/main/resources/public

# Package the latest React build
COPY --from=frontend-build /app/frontend/build/ \
    ./src/main/resources/public/

RUN ./gradlew bootJar --no-daemon


# ==========================================
# Stage 3: Run the application
# ==========================================

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=backend-build /app/backend/build/libs/*.jar app.jar

USER 10001:10001

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]