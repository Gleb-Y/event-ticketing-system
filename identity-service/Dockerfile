FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace

COPY pom.xml .
COPY common/pom.xml common/pom.xml
COPY gateway/pom.xml gateway/pom.xml
COPY identity-service/pom.xml identity-service/pom.xml
COPY booking-service/pom.xml booking-service/pom.xml
COPY event-service/pom.xml event-service/pom.xml
COPY payment-service/pom.xml payment-service/pom.xml
COPY common/src common/src
COPY identity-service/src identity-service/src

RUN mvn -B -ntp -pl identity-service -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S spring && adduser -S spring -G spring
COPY --from=build /workspace/identity-service/target/identity-service-1.0.0-SNAPSHOT.jar app.jar
USER spring
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
