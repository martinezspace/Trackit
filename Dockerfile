# One image recipe for every Spring Boot service. Build from the repo root:
#   docker build --build-arg SERVICE=investment-service .

# Build stage — compile and package one service
FROM maven:3.9.6-eclipse-temurin-21 AS build
ARG SERVICE
WORKDIR /app

# Maven needs every module's pom.xml to read the parent build
COPY pom.xml .
COPY libs/login/pom.xml libs/login/
COPY investment-service/pom.xml investment-service/
COPY bank-account-service/pom.xml bank-account-service/
COPY analytics-service/pom.xml analytics-service/
COPY social-service/pom.xml social-service/
COPY price-worker/pom.xml price-worker/

COPY libs/login/src libs/login/src
COPY ${SERVICE}/src ${SERVICE}/src
# The cache mount keeps downloaded dependencies between builds
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -pl ${SERVICE} -am package -DskipTests

# Run stage — lightweight image with just the JAR
FROM eclipse-temurin:21-jre-alpine
ARG SERVICE
WORKDIR /app
RUN adduser -S app
USER app
COPY --from=build /app/${SERVICE}/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
