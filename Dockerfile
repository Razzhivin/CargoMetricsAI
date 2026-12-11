FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# Existing POM does not bind repackage to the package lifecycle.
RUN mvn -B -ntp -DskipTests package org.springframework.boot:spring-boot-maven-plugin:4.0.1:repackage \
    && cp target/CargoMetricsAI-1.0-SNAPSHOT.jar /app/app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd --system app && useradd --system --gid app app
COPY --from=build /app/app.jar /app/app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-Xmx256m", "-jar", "/app/app.jar"]
