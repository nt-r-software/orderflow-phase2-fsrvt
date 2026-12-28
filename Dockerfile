FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline
COPY src src
COPY .github/workflows/ci.yml .github/workflows/ci.yml
# Tests need a Docker daemon (Testcontainers); they run with `mvn verify` before this step.
RUN mvn -B -ntp package -Dmaven.test.skip=true

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 orderflow
COPY --from=build /app/target/orderflow.jar /app/orderflow.jar
USER orderflow
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/orderflow.jar"]
