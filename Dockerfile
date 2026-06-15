# Build stage
FROM maven:3.9.6-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml .
# Download dependencies first (layer caching)
RUN mvn dependency:go-offline -q
COPY src ./src
RUN mvn clean package -DskipTests -q

# Run stage
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Create non-root user for security
RUN addgroup -S reviewpilot && adduser -S reviewpilot -G reviewpilot
USER reviewpilot

COPY --from=build /app/target/reviewpilot-0.0.1-SNAPSHOT.jar app.jar

# -Xmx380m keeps JVM inside Render's free-tier 512 MB limit
ENTRYPOINT ["java", "-Xmx380m", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]

EXPOSE 8080
