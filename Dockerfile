FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
# Les dates métier sont des LocalDateTime en heure de Paris (règle des 24h, schedulers)
ENV TZ=Europe/Paris
COPY --from=build /app/target/*.jar app.jar
ENTRYPOINT ["java", "-Duser.timezone=Europe/Paris", "-jar", "app.jar"]
