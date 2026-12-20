# Build stage: Maven 3.9 with Eclipse Temurin JDK 21
FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /build

# Copy Maven descriptor and source code
COPY pom.xml ./
COPY src ./src

# Package the Spring Boot executable JAR (tests are skipped at build time because
# SpringBootTest requires runtime database environment variables)
RUN mvn -B -DskipTests package

# Runtime stage: Eclipse Temurin 21 JRE
FROM eclipse-temurin:21-jre

WORKDIR /app

# Create non-root user and writable private upload directory
RUN groupadd --system appgroup \
    && useradd --system --gid appgroup --home-dir /app --shell /usr/sbin/nologin appuser \
    && mkdir -p /app/uploads/resumes \
    && chown -R appuser:appgroup /app \
    && chmod 750 /app/uploads/resumes

# Copy the built JAR with non-root ownership
COPY --from=builder --chown=appuser:appgroup /build/target/jobtrack-backend-0.0.1-SNAPSHOT.jar /app/app.jar

# Runtime configuration (all secrets and DB/mail settings are supplied via Render env vars)
ENV RESUME_UPLOAD_DIR=/app/uploads/resumes \
    TZ=UTC \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70.0 -XX:+UseSerialGC -Duser.timezone=UTC"

USER appuser

# Default local port; Render overrides this dynamically via the PORT environment variable
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
