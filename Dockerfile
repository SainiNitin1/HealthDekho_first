# syntax=docker/dockerfile:1
# One image: the React app is built first and packaged inside the Spring Boot jar as static content.

FROM node:20-alpine AS frontend
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json* ./
RUN npm install --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /app
COPY backend/pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY backend/src ./src
COPY --from=frontend /app/dist ./src/main/resources/static
# Unit and integration tests run as part of the image build; pass --build-arg SKIP_TESTS=true to skip them.
ARG SKIP_TESTS=false
RUN mvn -B package -DskipTests=${SKIP_TESTS}

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home healthdekho
WORKDIR /app
COPY --from=backend /app/target/healthdekho-ims.jar app.jar
USER 10001
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
