# Build stage
FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B

# Runtime stage
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN mkdir -p /app/uploads /app/data

COPY --from=build /app/target/campusflow-erp-1.0.0.jar app.jar

EXPOSE 8095

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom"

ENTRYPOINT ["sh", "-c", "if [ -z \"$SPRING_PROFILES_ACTIVE\" ]; then if [ -n \"$PG_HOST\" ] || [ -n \"$DATABASE_URL\" ]; then export SPRING_PROFILES_ACTIVE=postgres; elif [ -z \"$DB_HOST\" ]; then export SPRING_PROFILES_ACTIVE=dev; fi; fi; exec java $JAVA_OPTS -jar app.jar --server.port=${PORT:-8095}"]
