FROM maven:3.9.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY . .

RUN mvn clean package -DskipTests

FROM eclipse-temurin:21-jdk

WORKDIR /app

COPY --from=builder /app/target/*.jar app.jar

# Sincronizamos la wallet de la misma manera exacta
COPY --from=builder /app/src/main/resources/wallet /app/wallet

# Exponemos el puerto propio de ms-pagos
EXPOSE 8084

ENTRYPOINT ["java","-jar","app.jar"]