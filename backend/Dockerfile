# Production image (FIX-081, docs/infrastructure.md §6). Build context: backend/.
#   docker build -t fixbox-api backend
# Every setting comes from the host's environment variables (application-prod.yml has no defaults).

FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
# Wrapper and build scripts first, so the Gradle download and dependencies stay cached between builds.
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN ./gradlew --no-daemon bootJar \
    && cp "$(ls build/libs/*.jar | grep -v -- '-plain.jar')" app.jar

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home fixbox
WORKDIR /app
COPY --from=build /src/app.jar app.jar
USER fixbox
# Heap at 60 % leaves room for metaspace and threads in a 512 MB container (measured ~400 MB at 75 %).
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
