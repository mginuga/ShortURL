# syntax=docker/dockerfile:1
# Application image (MVP 3). Base images are pinned by digest, like PostgreSQL (D-13).

FROM eclipse-temurin:25-jdk-alpine@sha256:22edbb1021420ae6e248519d1af07577742314d67d4c60fcbb2e285b7e47fa78 AS build
WORKDIR /src
COPY .mvn/ .mvn/
COPY mvnw pom.xml spotbugs-exclude.xml ./
COPY src/ src/
# Tests and quality gates run with ./mvnw verify outside the image build.
RUN --mount=type=cache,target=/root/.m2 sh mvnw -B -q package -DskipTests

FROM eclipse-temurin:25-jre-alpine@sha256:69c2a26e9894016e274c880fa542956d005b3755f84db765145185e87405bd89
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY --from=build /src/target/url-shortener-0.1.0-SNAPSHOT.jar app.jar
USER app
EXPOSE 8080
HEALTHCHECK --interval=5s --timeout=3s --start-period=30s --retries=10 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health >/dev/null || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
