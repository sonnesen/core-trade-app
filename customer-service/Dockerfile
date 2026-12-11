# syntax=docker/dockerfile:1

# ---------- Stage 1: build ----------
# Maven pelo wrapper do módulo (mesma versão de .mvn/wrapper/maven-wrapper.properties usada no CI).
FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /workspace

COPY .mvn ./.mvn
COPY mvnw pom.xml ./
COPY src ./src
# O cache do BuildKit guarda o ~/.m2 entre builds (no lugar do antigo "go-offline || true", que
# engolia erros). Os testes ficam fora da imagem: precisam de Docker (Testcontainers) e já rodam no CI.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -q clean package -DskipTests

# ---------- Stage 2: runtime ----------
FROM eclipse-temurin:25-jre-noble AS runtime

RUN groupadd --system customerservice && useradd --system --gid customerservice customerservice
WORKDIR /app
COPY --from=build /workspace/target/*.jar app.jar
RUN chown -R customerservice:customerservice /app
USER customerservice

# HTTPS com mTLS (server.port em application.yml).
EXPOSE 8081
# Os keystores não vão na imagem. Com WORKDIR /app, o caminho padrão ../certificates/customer-service/ aponta
# para /certificates/customer-service/: monte a pasta certificates/ do repositório em /certificates
# (ver "Rodando em container" no README) ou aponte SERVER_SSL_KEY_STORE/SERVER_SSL_TRUST_STORE.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
