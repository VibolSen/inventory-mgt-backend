# Multi-stage build for inventory-mgt-backend (Spring Boot 4.2 / Java 26)
FROM container-registry.oracle.com/java/openjdk:26 AS builder
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B
COPY src src
RUN ./mvnw clean package -DskipTests -B

FROM container-registry.oracle.com/java/openjdk:26
WORKDIR /app
COPY --from=builder /app/target/inventory-mgt-backend-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "app.jar"]
