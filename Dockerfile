# ---- build stage: compile and package the jar --------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline          # cached layer: only re-runs when pom.xml changes
COPY src src
RUN mvn -B -q package -DskipTests

# ---- run stage: just a JRE and the jar ---------------------------------------
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 copilot     # never run as root
COPY --from=build /app/target/career-copilot-backend-*.jar app.jar
USER copilot
EXPOSE 8000
# MaxRAMPercentage: use 75% of the container's memory limit for the heap.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
