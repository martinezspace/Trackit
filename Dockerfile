# One image recipe for every service. Build from the repo root:
#   docker build --build-arg SERVICE=investment-service .
# scripts/deploy.sh builds them for the live server, which has an ARM processor (--platform linux/arm64).

# Build stage — compile and package one service. Always on this computer's own processor, because a jar runs on any.
FROM --platform=$BUILDPLATFORM maven:3.9.6-eclipse-temurin-21 AS build
ARG SERVICE
WORKDIR /app

# Maven needs every module's pom.xml to read the parent build
COPY pom.xml .
COPY libs/login/pom.xml libs/login/
COPY libs/tables/pom.xml libs/tables/
COPY investment-service/pom.xml investment-service/
COPY bank-account-service/pom.xml bank-account-service/
COPY analytics-service/pom.xml analytics-service/
COPY social-service/pom.xml social-service/
COPY price-worker/pom.xml price-worker/

COPY libs/login/src libs/login/src
COPY libs/tables/src libs/tables/src
COPY ${SERVICE}/src ${SERVICE}/src
# The cache mount keeps downloaded dependencies between builds
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -pl ${SERVICE} -am package -DskipTests

# Run stage — lightweight image with just the JAR
FROM eclipse-temurin:21-jre-alpine
ARG SERVICE
WORKDIR /app
# A number instead of a new user, because nothing can be run here while building for another processor
USER 10001
# Without the one that starts with "original-", which price-worker's build leaves behind
COPY --from=build /app/${SERVICE}/target/${SERVICE}-*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
