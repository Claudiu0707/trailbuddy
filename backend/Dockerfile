FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B package -DskipTests

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 trailbuddy && mkdir -p /data/uploads && chown trailbuddy /data/uploads
WORKDIR /app
COPY --from=build /app/target/trailbuddy-backend-*.jar app.jar
USER trailbuddy
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
