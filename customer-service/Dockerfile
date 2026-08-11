# syntax=docker/dockerfile:1

# ---------- Stage 1: build ----------
FROM maven:3.9-eclipse-temurin-25-noble AS build
WORKDIR /workspace

# Cacheia as dependencias do Maven em uma camada separada do codigo-fonte
COPY pom.xml .
RUN mvn -B -q dependency:go-offline || true

COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ---------- Stage 2: runtime ----------
FROM eclipse-temurin:25-jre-noble AS runtime

RUN groupadd --system customerservice && useradd --system --gid customerservice customerservice
WORKDIR /app
COPY --from=build /workspace/target/*.jar app.jar
RUN chown -R customerservice:customerservice /app
USER customerservice

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
