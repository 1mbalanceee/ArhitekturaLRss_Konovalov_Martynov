FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp dependency:resolve
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp clean verify

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN groupadd --system jewelry && useradd --system --gid jewelry jewelry
COPY --from=build --chown=jewelry:jewelry /build/target/jewelry-jms.jar /app/app.jar
USER jewelry
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
