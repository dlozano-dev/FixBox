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
COPY --from=build /src/app.jar /tmp/app.jar
# Class Data Sharing (D-63): extract the jar, then a training run (context refresh only, no DB:
# Flyway, schema validation and JDBC metadata are off, dummy env values) writes app.jsa.
# Same JRE, same jar path and same GC as at runtime, otherwise the JVM silently ignores the archive.
RUN java -Djarmode=tools -jar /tmp/app.jar extract --destination /app && rm /tmp/app.jar \
    && SPRING_PROFILES_ACTIVE=prod DB_HOST=localhost DB_PORT=1 DB_NAME=x DB_USER=x DB_PASSWORD=x \
       MAIL_HOST=localhost MAIL_PORT=25 MAIL_FROM=cds@localhost APP_BASE_URL=http://localhost \
       CORS_ALLOWED_ORIGINS=http://localhost STORAGE_ENDPOINT=http://localhost STORAGE_REGION=auto \
       STORAGE_BUCKET=x STORAGE_ACCESS_KEY=x STORAGE_SECRET_KEY=x \
       java -XX:+UseSerialGC -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh \
         -Dspring.flyway.enabled=false -Dspring.jpa.hibernate.ddl-auto=none \
         -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
         -Dspring.jpa.database-platform=org.hibernate.dialect.MySQLDialect \
         -Dspring.datasource.hikari.connection-timeout=250 \
         -jar app.jar > /dev/null \
    && test -s app.jsa
USER fixbox
# Heap at 60 % leaves room for metaspace and threads in a 512 MB container (measured ~400 MB at 75 %).
# Serial GC suits one shared CPU; C1-only JIT starts faster and burns less of the throttled CPU (D-63).
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:SharedArchiveFile=app.jsa"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
