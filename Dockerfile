FROM node:22-bookworm-slim AS frontend

WORKDIR /app

COPY frontend/package*.json ./
RUN npm ci

COPY frontend/ ./
RUN npm run build


FROM maven:3.9-eclipse-temurin-21 AS backend

WORKDIR /app

COPY backend/pom.xml ./
COPY backend/src ./src

COPY --from=frontend /app/dist ./src/main/resources/static

RUN mvn -B clean verify


FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=backend /app/target/ledger.jar ledger.jar

EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50.0", "-jar", "ledger.jar"]