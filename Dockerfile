FROM maven:3.9.11-eclipse-temurin-21 AS build

WORKDIR /workspace
COPY commonservice/pom.xml commonservice/pom.xml
COPY commonservice/src/main commonservice/src/main
RUN mvn -B -ntp -f commonservice/pom.xml -Dmaven.test.skip=true install

ARG SERVICE
COPY ${SERVICE}/pom.xml ${SERVICE}/pom.xml
COPY ${SERVICE}/src/main ${SERVICE}/src/main
RUN mvn -B -ntp -f ${SERVICE}/pom.xml -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-jammy
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 --create-home app \
    && mkdir -p /app /data \
    && chown -R app:app /app /data

WORKDIR /app
ARG SERVICE
COPY --from=build --chown=app:app /workspace/${SERVICE}/target/${SERVICE}-0.0.1-SNAPSHOT.jar /app/app.jar
USER app
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
