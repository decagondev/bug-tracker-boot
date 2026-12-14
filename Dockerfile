# The Bugzooky container image (W9.S6): the executable jar on a Java 21 runtime, nothing else.
#
# Build the jar first, with the React app in it, then the image:
#   ./mvnw -Pfrontend package -DskipTests
#   docker build -t bugzooky-boot .
#
# It runs with the prod profile: PostgreSQL (set BUGZOOKY_DB_URL, BUGZOOKY_DB_USER and
# BUGZOOKY_DB_PASSWORD when you run it; none is in the image), no seed data, JSON logs on stdout.
# "docker compose --profile app up --build" runs it beside the database from compose.yaml.

# The official Eclipse Temurin runtime (no compiler), pinned by digest so a rebuild gets the same base.
# To update: docker pull eclipse-temurin:21-jre, then copy the new digest here.
FROM eclipse-temurin:21-jre@sha256:29a28010cbba870b62ada5c495c258393aef8476c9ba886059de4901024bbd6b

# Its own user, without a shell or a password: the app needs to write nothing but its temporary files.
RUN useradd --system --uid 10001 --user-group --home-dir /app --shell /usr/sbin/nologin bugzooky
WORKDIR /app
COPY target/bugzooky-boot.jar /app/bugzooky-boot.jar
USER 10001

ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080

# Ready when the app answers and its database does (the readiness probe, see docs/README.md).
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 CMD curl -fsS http://localhost:8080/examples/actuator/health/readiness || exit 1

# The JVM sizes its heap from the container's memory limit, not the host's. (Given here and not in
# JAVA_TOOL_OPTIONS, which makes the JVM print a line that isn't JSON before the app's logs.)
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/bugzooky-boot.jar"]
