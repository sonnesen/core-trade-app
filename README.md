# core-trade-app

Sistema de gestão de pedidos/clientes (trade/order-management) construído como um conjunto de
microsserviços independentes em Spring Boot, com **mTLS** entre serviços e **OAuth2/JWT**
(Keycloak) para autenticação de usuário final. Não há POM agregador — cada módulo é construído e
executado a partir do seu próprio diretório.

## Arquitetura

```
                    ┌──────────────┐
   client cert +    │  Kong (8443) │  ── valida JWT (RS256) + mTLS na borda
   JWT Keycloak ───▶│   gateway    │
                    └──────┬───────┘
                           │ mTLS (host-gateway)
        ┌──────────────────┼──────────────────┐
        ▼                  ▼                  ▼
 customer-service    order-service       user-service
    (:8081)             (:8082)             (:8083)
        ▲                  │
        └── Feign + mTLS ──┘ (valida customerId, encaminha o JWT do usuário)

 Postgres: 1 instância, 1 schema + 1 role por serviço (customers/orders/users/keycloak/kong)
 Keycloak: autentica contra users.tb_users via SPI custom (keycloak-user-storage), realm my-realm
```

### Módulos

| Módulo | Porta | Responsabilidade |
|---|---|---|
| `customer-service` | 8081 | Gerencia clientes (`customers.tb_customers`) |
| `order-service` | 8082 | Gerencia pedidos (`orders.tb_orders`); ao criar um pedido, valida o `customerId` chamando `customer-service` via OpenFeign (mTLS) |
| `user-service` | 8083 | Gerencia `users.tb_users` (username/email/password_hash/enabled) — tabela também lida em modo **somente leitura** pelo `keycloak-user-storage` para autenticação |
| `keycloak-user-storage` | — | Provider SPI custom do Keycloak (jar fat/shaded) que autentica direto contra `users.tb_users` via JDBC/HikariCP, no lugar da tabela de usuários nativa do Keycloak. Roda *dentro* do processo do Keycloak |
| `dev-infrastructure` | — | Stack local via `docker compose`: Postgres + Keycloak (com o jar da SPI e `realm.json` auto-importado) + Kong (API gateway, mTLS + validação de JWT na borda, com a UI admin Kong Manager) |
| `certificates` | — | Scripts que geram uma CA local e certs/truststores mTLS por serviço |

### Pontos-chave da arquitetura

- **Isolamento de dados**: uma instância Postgres (`microservices`), um schema + uma role de banco
  por serviço (`customers`/`orders`/`users`/`keycloak`), provisionados por
  `dev-infrastructure/postgres/init/01-create-schemas.sql`. A URL JDBC de cada serviço define
  `currentSchema=<schema>` e usuário próprio — nenhuma role tem privilégio fora do seu schema.
  Migrations Flyway de cada serviço ficam restritas ao próprio schema.
- **IDs**: chaves primárias são `TEXT PRIMARY KEY DEFAULT gen_random_uuid()::text`, geradas pelo
  Postgres. Entidades novas devem ser construídas com `id = null` (Spring Data JDBC usa
  `id == null` para decidir entre INSERT/UPDATE).
- **Auth (usuário final → serviços)**: Keycloak emite JWTs (realm `my-realm`, roles `ADMIN`/
  `OPERATOR`). Cada serviço tem seu próprio `SecurityConfig` + `CustomJwtAuthenticationConverter`
  mapeando `realm_access.roles` → `ROLE_*`. Leituras e escritas em `customer-service` e
  `order-service` exigem ADMIN ou OPERATOR; em `user-service`, apenas ADMIN. `/actuator/health` e `/actuator/info`
  são sempre públicos; CSRF desabilitado (resource servers stateless).
- **Serviço-a-serviço (order-service → customer-service)**: cliente OpenFeign sobre mTLS
  (Apache HttpClient5 + `SslBundle`); o JWT do chamador é repassado de forma transparente
  (`JwtForwardingInterceptor`), então o `customer-service` enxerga o token original do usuário.
- **mTLS em todo lugar**: todo serviço escuta apenas em HTTPS com `client-auth: need`, usando
  keystores/truststores PKCS12 por serviço sob `certificates/<service>/`, gerados por uma CA local
  (`certificates/generate-all.sh`).
- **API gateway (Kong)**: Kong (Postgres-backed) fica na frente dos 3 serviços, que rodam
  no host (não containerizados) — Kong os alcança via `extra_hosts: host-gateway`. O listener
  público (8443) exige certificado de cliente (mTLS) e valida o JWT do Keycloak via plugin `jwt`
  do Kong (RS256, chave pública fixa capturada no bootstrap — sem refresh automático de JWKS).
  Autorização (ADMIN/OPERATOR) continua exclusivamente em cada serviço Spring; o Kong só valida
  validade/assinatura do token. A UI admin é o Kong Manager OSS, da própria imagem do Kong, em
  `http://localhost:8002`.
- **Soft-delete/cancelamento**: `Customer`/`User` usam a flag `enabled` (nunca deletados
  fisicamente). `Order` transiciona `status` para `CANCELLED` ao "deletar"
  (PENDING → CONFIRMED → CANCELLED) — cancelar um pedido já cancelado é no-op. No `PUT`,
  transições fora desse fluxo (sair de `CANCELLED`, voltar para `PENDING`) e mudanças de
  descrição/valor fora de `PENDING` respondem 409.

## Pré-requisitos

- Java 25 (JDK) — os três serviços Spring Boot usam esse toolchain
  (`keycloak-user-storage` compila para bytecode Java 21, ver observação abaixo)
- Docker + Docker Compose (infraestrutura local)
- Nenhum Maven precisa estar instalado globalmente — cada módulo usa o Maven Wrapper (`./mvnw`)

## Como rodar localmente

### 1. Gerar os certificados mTLS

```bash
cd certificates
./generate-all.sh            # gera a CA + certs que estiverem faltando (idempotente)
```

### 2. Subir a infraestrutura (Postgres + Keycloak + Kong)

```bash
cd dev-infrastructure
cp .env.example .env     # credenciais de dev (gitignored); o compose não sobe sem ele
docker compose up -d
```

Isso sobe Postgres, Keycloak (com a SPI e o `realm.json` importados), Kong (proxy `:8443` / Admin
API `:8001`, com Services/Routes/plugin JWT pré-semeados pelo container `kong-bootstrap`) e o Kong
Manager (`http://localhost:8002`, UI admin sem configuração extra).

Todas as portas do compose são publicadas só em `127.0.0.1` (Postgres, Keycloak e Admin API do Kong
têm senhas padrão ou nenhuma autenticação): acesse por `localhost`, não pelo IP da máquina na rede.

> ⚠️ `postgres/init/*.sql` só roda contra um volume `postgres-data` **novo**. Se você já tinha um
> volume de antes, rode `docker compose down -v` (destrói tudo, inclusive dados do Keycloak) ou
> aplique o script `02-create-kong-konga-schemas.sql` manualmente. O mesmo vale para senhas
> trocadas no `.env`: as roles já criadas mantêm a senha antiga.

### 3. Subir os três serviços Spring Boot

Os serviços **não** fazem parte do compose — rode cada um separadamente para o Kong ter algo para
proxiar:

```bash
cd customer-service && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev   # :8081
cd order-service     && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev   # :8082
cd user-service      && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev   # :8083
```

Cada módulo também tem uma config no `.vscode/launch.json` (raiz do repo, versionado) que roda o
app com um `envFile` de `<service>/.env` (gitignored — use `<service>/.env.example` como
template) para overrides locais de
`DB_HOST`/`DB_USER`/`DB_PASS`/`KEYCLOAK_ISSUER`/`SERVER_SSL_KEY_STORE`/`SERVER_SSL_TRUST_STORE`/etc.
`SERVER_SSL_KEY_STORE`/`SERVER_SSL_TRUST_STORE` já têm como padrão `../certificates/<service>/<service>.p12` e
`../certificates/<service>/truststore.p12` (relativo ao próprio diretório do serviço, já que é de
lá que ele normalmente roda) — nenhum `.env` é necessário para rodar do zero; sobrescreva só se
precisar de um path absoluto, credenciais diferentes ou certs em outro lugar. Em `order-service`,
`CUSTOMER_SERVICE_URL` (default `https://localhost:8081`) segue a mesma lógica, caso
`customer-service` rode em outro host/porta.

## Comandos comuns

Rodar sempre a partir do diretório do módulo (não há POM raiz):

```bash
./mvnw spring-boot:run                                                 # roda o serviço
./mvnw test                                                            # roda todos os testes
./mvnw test -Dtest=CustomerServiceTest                                 # uma classe de teste
./mvnw test -Dtest=CustomerServiceTest#createThrowsWhenEmailDuplicate  # um método de teste
./mvnw clean package                                                   # builda o jar (target/*.jar)
```

### `keycloak-user-storage`

Depois de qualquer mudança, o jar da SPI precisa ser **rebuildado e copiado manualmente**:

```bash
(cd keycloak-user-storage && ./mvnw clean package)
cp keycloak-user-storage/target/keycloak-user-storage-1.0.0.jar dev-infrastructure/providers/
docker compose -f dev-infrastructure/compose.yaml restart keycloak
```

(O diretório `providers/` inteiro é montado, não o jar isolado — montar só o arquivo quebra o
classloader de providers do Quarkus.)

## Testando a API manualmente

Cada serviço tem uma collection Postman (v2.1) em `docs/<service>.postman_collection.json` com um
fluxo funcional: obter token no Keycloak → exercitar os endpoints, incluindo casos de falha
esperada (401 sem token, 400 para `customerId` inválido, 404 para recurso inexistente). Veja
`order-service/docs/order-service.postman_collection.json` para o fluxo completo entre serviços
(token → criar cliente → criar/atualizar/cancelar pedido). Há também
`dev-infrastructure/docs/kong-gateway.postman_collection.json`, que exercita os três serviços
passando pelo gateway Kong (`https://localhost:8443`) em vez de bater direto na porta de cada um.

Cada collection documenta no `info.description` o setup mTLS necessário no Postman: configurar um
certificado de cliente em Settings → Certificates (um dos `.p12` por serviço em
`certificates/<service>/`, senha `changeit`), além de importar `certificates/ca/ca.crt` como CA
confiável ou desabilitar a verificação de certificado SSL para testes locais.

## Rodando em container

Os três serviços têm `Dockerfile` (build com o Maven Wrapper do módulo; precisa de BuildKit, padrão
no Docker atual). Os keystores não entram na imagem: gere-os (passo 1 de "Como rodar localmente") e
monte a pasta `certificates/` em `/certificates`, que é para onde o caminho padrão
`../certificates/<serviço>/` aponta a partir de `/app`:

```bash
docker build -t customer-service customer-service
docker run --rm -p 8081:8081 \
  --user "$(id -u):$(id -g)" \
  -v "$PWD/certificates:/certificates:ro" \
  -e DB_HOST=host.docker.internal -e DB_PASS=customers_password \
  -e SERVER_SSL_KEY_STORE_PASSWORD=changeit -e SERVER_SSL_TRUST_STORE_PASSWORD=changeit \
  -e KEYCLOAK_JWK_SET_URI=http://host.docker.internal:8080/realms/my-realm/protocol/openid-connect/certs \
  customer-service
```

Sem o perfil `dev`, as senhas (`DB_PASS` e as dos keystores) são obrigatórias: o serviço para na
inicialização dizendo quais faltam. Os valores acima são os de desenvolvimento.

Portas: customer-service 8081, order-service 8082, user-service 8083 (todas HTTPS com mTLS). No
Linux, acrescente `--add-host=host.docker.internal:host-gateway` para alcançar o Postgres e o
Keycloak do host. O `--user` faz o container rodar com o seu usuário, porque o `generate-all.sh` cria
as chaves (`<serviço>.p12`) legíveis só pelo dono; não abra as permissões delas. Só a URL das chaves
muda: o issuer continua `http://localhost:8080/...`, que é o `iss` dos tokens emitidos pelo Keycloak
do compose (`KC_HOSTNAME: localhost`).

## Observações importantes (build/infra)

- Use `spring-boot-starter-data-jdbc`, não apenas `spring-boot-starter-jdbc` — este último só traz
  `JdbcTemplate`/HikariCP/datasource, não o Spring Data JDBC de fato
  (`CrudRepository`/`@Table`/`@Id`).
- Spring Boot 4 precisa da dependência explícita `spring-boot-flyway` (separada de
  `spring-boot-autoconfigure`) para o `FlywayAutoConfiguration` ser reconhecido —
  `flyway-database-postgresql` sozinho não é suficiente.
- `keycloak-user-storage` **precisa** compilar para bytecode Java 21: ele roda dentro do container
  Keycloak 26, que embarca JDK 21. Compilar para 25 gera um class file que a JVM do container não
  consegue carregar, e o Quarkus/Jandex mascara o `UnsupportedClassVersionError` real como um
  `NullPointerException` enganoso em `OpenContainerPathTree.getRoots` durante `kc.sh build`
  (issue conhecida: keycloak/keycloak#36482, quarkusio/quarkus#45650).
- Nesse mesmo módulo, a dependência do driver Postgres é `scope=provided` (o runtime Quarkus do
  Keycloak já a embute) e `META-INF/versions/**` (conteúdo de multi-release jar) é excluído do jar
  shaded — ambos evitam esse mesmo modo de falha (NPE mascarado) durante `kc.sh build`.
- Mockito em `keycloak-user-storage` precisa de `-Dnet.bytebuddy.experimental=true` (já configurado
  no surefire do `pom.xml`) para o Byte Buddy conseguir mockar classes concretas sob a JVM de build
  Java 25.

## Customização de certificados

Valores customizáveis (senha do keystore, validade de cert/CA em dias, tamanho de chave RSA,
digest de assinatura, CN da CA, alias do truststore, key usage/extended key usage, SAN localhost
padrão) ficam em `certificates/certs.properties`, carregado por `generate-ca.sh`/
`generate-service-cert.sh` via `source` se o arquivo existir. Qualquer chave omitida (ou o arquivo
inteiro ausente) cai nos defaults hardcoded atuais dos scripts.

```bash
cd certificates
./generate-all.sh --force    # regenera a CA e todos os certs (invalida os certs antigos)
```
