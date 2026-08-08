#!/usr/bin/env sh
# dev-infrastructure/kong/bootstrap.sh
#
# Roda uma única vez (serviço "kong-bootstrap") contra a Admin API do Kong (http://kong:8001,
# HTTP puro - só acessível dentro da rede do compose) pra provisionar:
#   - o certificado do Kong (identidade mTLS de saída, kong -> customer/order/user-service)
#   - a CA raiz (kong confia nela pra validar o certificado de servidor dos 3 serviços)
#   - 3 Services + 3 Routes (um por microsserviço)
#   - o plugin "jwt" global (valida assinatura RS256 + expiração dos tokens do Keycloak)
#   - um Consumer com a chave pública RS256 do realm my-realm
#
# Idempotente: usa PUT (upsert por nome) nas entidades com chave única suportada pela Admin
# API (services, routes, consumers, plugins via instance_name) e checagem "GET antes de criar"
# nas que não têm chave natural (certificates, ca_certificates, credencial jwt) - assim rodar
# `docker compose up` de novo sem apagar o volume do Postgres não quebra com 409/duplicado.

set -eu

KONG_ADMIN="http://kong:8001"
KEYCLOAK_REALM_URL="http://keycloak:8080/realms/my-realm"
CERTS_DIR="/certs"

echo "### Aguardando o realm my-realm ficar disponível no Keycloak ###"
i=0
until curl -sf "${KEYCLOAK_REALM_URL}" > /dev/null 2>&1; do
  i=$((i + 1))
  if [ "${i}" -ge 30 ]; then
    echo "ERRO: Keycloak não respondeu em ${KEYCLOAK_REALM_URL} após 30 tentativas (--import-realm pode não ter concluído ainda)" >&2
    exit 1
  fi
  echo "  ainda não pronto (tentativa ${i}/30) - aguardando 2s..."
  sleep 2
done

echo "### Certificado do Kong (kong.crt/kong.key) - upsert por tag ###"
KONG_CERT_ID=$(curl -sf "${KONG_ADMIN}/certificates?tags=core-trade-app" | jq -r '.data[0].id // empty')
if [ -z "${KONG_CERT_ID}" ]; then
  KONG_CERT_ID=$(curl -sf -X POST "${KONG_ADMIN}/certificates" \
    --data-urlencode "cert=$(cat "${CERTS_DIR}/kong/kong.crt")" \
    --data-urlencode "key=$(cat "${CERTS_DIR}/kong/kong.key")" \
    -d "tags[]=core-trade-app" \
    | jq -r '.id')
fi
echo "  certificate id: ${KONG_CERT_ID}"

echo "### CA raiz (ca.crt) - upsert por tag ###"
CA_CERT_ID=$(curl -sf "${KONG_ADMIN}/ca_certificates?tags=core-trade-app" | jq -r '.data[0].id // empty')
if [ -z "${CA_CERT_ID}" ]; then
  CA_CERT_ID=$(curl -sf -X POST "${KONG_ADMIN}/ca_certificates" \
    --data-urlencode "cert=$(cat "${CERTS_DIR}/ca/ca.crt")" \
    -d "tags[]=core-trade-app" \
    | jq -r '.id')
fi
echo "  ca_certificate id: ${CA_CERT_ID}"

create_service_and_route() {
  name="$1"; host="$2"; port="$3"; path="$4"

  echo "### Service: ${name} (https://${host}:${port}) ###"
  curl -sf -X PUT "${KONG_ADMIN}/services/${name}" \
    -d "protocol=https" \
    -d "host=${host}" \
    -d "port=${port}" \
    -d "client_certificate.id=${KONG_CERT_ID}" \
    -d "ca_certificates[]=${CA_CERT_ID}" \
    -d "tls_verify=true" \
    > /dev/null

  echo "### Route: ${path} -> ${name} ###"
  curl -sf -X PUT "${KONG_ADMIN}/routes/${name}-route" \
    -d "service.name=${name}" \
    -d "paths[]=${path}" \
    -d "strip_path=false" \
    -d "protocols[]=https" \
    > /dev/null
}

# Paths batem 1:1 com os @RequestMapping reais dos controllers (confirmado no código):
#   CustomerController -> /v1/customers, OrderController -> /v1/orders, UserController -> /v1/users
create_service_and_route "customer-service" "customers.local" "8081" "/v1/customers"
create_service_and_route "order-service"    "orders.local"    "8082" "/v1/orders"
create_service_and_route "user-service"     "users.local"     "8083" "/v1/users"

echo "### Plugin jwt global (instance_name fixo -> upsert idempotente) ###"
# claims_to_verify vem vazio por padrão no plugin jwt - sem isso, um token expirado ainda
# passaria (assinatura válida != token válido no tempo).
curl -sf -X PUT "${KONG_ADMIN}/plugins/jwt-global" \
  -d "name=jwt" \
  -d "config.claims_to_verify=exp" \
  > /dev/null

echo "### Consumer pro realm my-realm ###"
curl -sf -X PUT "${KONG_ADMIN}/consumers/keycloak-my-realm" > /dev/null

echo "### Credencial jwt (chave pública RS256 do realm) ###"
EXISTING_JWT_CRED=$(curl -sf "${KONG_ADMIN}/consumers/keycloak-my-realm/jwt" | jq -r '.data[0].id // empty')
if [ -z "${EXISTING_JWT_CRED}" ]; then
  REALM_PUBLIC_KEY_RAW=$(curl -sf "${KEYCLOAK_REALM_URL}" | jq -r '.public_key')
  REALM_PUBLIC_KEY_PEM="-----BEGIN PUBLIC KEY-----
$(echo "${REALM_PUBLIC_KEY_RAW}" | fold -w 64)
-----END PUBLIC KEY-----"

  # "key" precisa bater com a claim "iss" do token (default do plugin jwt) - o Keycloak deste
  # stack (KC_HOSTNAME: localhost) emite tokens com iss=http://localhost:8080/realms/my-realm,
  # o mesmo valor já usado em issuer-uri por customer/order/user-service.
  curl -sf -X POST "${KONG_ADMIN}/consumers/keycloak-my-realm/jwt" \
    -d "algorithm=RS256" \
    -d "key=http://localhost:8080/realms/my-realm" \
    --data-urlencode "rsa_public_key=${REALM_PUBLIC_KEY_PEM}" \
    > /dev/null
  echo "  credencial jwt criada"
else
  echo "  credencial jwt já existe (id ${EXISTING_JWT_CRED}), nada a fazer"
fi

echo "### Bootstrap do Kong concluído ###"
