# ---- Build stage: compile the Spring Boot application with Maven ----
FROM maven:3.9-eclipse-temurin-21-alpine AS build
RUN echo "os-refresh 2026-12-21" && apk upgrade --no-cache
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q -DskipTests dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

# ---- Runtime stage: Alpine JDK image (needs javac for the Code Lab compiler), runs as a non-root user ----
FROM eclipse-temurin:21-jdk-alpine
RUN echo "os-refresh 2026-12-21" && apk upgrade --no-cache
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY --from=build /app/target/codequest-*.jar /app/app.jar
USER app
ENV PORT=3000
EXPOSE 3000
ENTRYPOINT ["sh", "-c", "exec java -jar /app/app.jar --server.port=${PORT:-3000}"]
