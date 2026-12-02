FROM gradle:8.12-jdk17 AS build
USER root
RUN mkdir -p /workspace && chown gradle:gradle /workspace
WORKDIR /workspace
USER gradle
COPY --chown=gradle:gradle build.gradle settings.gradle ./
COPY --chown=gradle:gradle src ./src
RUN gradle bootJar --no-daemon

FROM eclipse-temurin:17-jre-jammy
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 10001 tusori \
    && useradd --uid 10001 --gid tusori --no-create-home --shell /usr/sbin/nologin tusori
WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/build/libs/tusori-backend-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
