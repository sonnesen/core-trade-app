#!/usr/bin/env bash
#
# Gera o par de chave/certificado mTLS de um serviço, assinado pela CA local
# (certificates/ca/), e empacota tudo em PKCS12 (keystore + truststore) pronto pro
# server.ssl.* do Spring Boot.
#
# Ao contrário dos certificados originais (gerados manualmente), este script SEMPRE inclui
# Subject Alternative Name (SAN) no certificado - não só o CN. Sem SAN, clientes TLS modernos
# (ex: Apache HttpClient5, usado pelo order-service pra chamar customer-service via mTLS) não
# fazem fallback pro CN e rejeitam o handshake com "No subject alternative names present"
# (RFC 6125/2818). Por padrão também inclui "localhost"/"127.0.0.1" como SAN extra, pra permitir
# testar o serviço localmente sem precisar editar /etc/hosts.
#
# Uso:
#   ./generate-service-cert.sh <nome-do-serviço> <dns-principal> [SAN adicional ...]
#   ./generate-service-cert.sh customer-service customers.local
#   ./generate-service-cert.sh customer-service customers.local extra.local IP:10.0.0.5
#
# Flags:
#   --force        sobrescreve os arquivos mesmo se já existirem
#   --no-localhost não adiciona localhost/127.0.0.1 como SAN extra
#
# Pré-requisito: certificates/ca/ca.key e ca.crt já existentes (rode generate-ca.sh antes).
#
# Valores customizáveis (senha, validade, tamanho de chave, key usage, etc.) vêm de
# certificates/certs.properties, se existir - qualquer chave ausente (ou o arquivo inteiro
# ausente) cai no valor padrão atual, definido logo abaixo.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CA_DIR="${SCRIPT_DIR}/ca"
CA_KEY="${CA_DIR}/ca.key"
CA_CRT="${CA_DIR}/ca.crt"

PROPERTIES_FILE="${SCRIPT_DIR}/certs.properties"
if [[ -f "${PROPERTIES_FILE}" ]]; then
  set -a
  # shellcheck disable=SC1090
  source "${PROPERTIES_FILE}"
  set +a
fi

: "${KEYSTORE_PASSWORD:=changeit}"
: "${CERT_DAYS:=365}"
: "${KEY_SIZE:=2048}"
: "${SIGNATURE_ALG:=sha256}"
: "${TRUSTSTORE_ALIAS:=root-ca}"
: "${KEY_USAGE:=digitalSignature, keyEncipherment}"
: "${EXTENDED_KEY_USAGE:=serverAuth, clientAuth}"
: "${ADD_LOCALHOST_DEFAULT:=true}"

FORCE=false
ADD_LOCALHOST="${ADD_LOCALHOST_DEFAULT}"
POSITIONAL=()

for arg in "$@"; do
  case "${arg}" in
    --force) FORCE=true ;;
    --no-localhost) ADD_LOCALHOST=false ;;
    *) POSITIONAL+=("${arg}") ;;
  esac
done

if [[ ${#POSITIONAL[@]} -lt 2 ]]; then
  echo "Uso: $0 <nome-do-serviço> <dns-principal> [SAN adicional ...] [--force] [--no-localhost]" >&2
  exit 1
fi

SERVICE_NAME="${POSITIONAL[0]}"
PRIMARY_DNS="${POSITIONAL[1]}"
EXTRA_SANS=("${POSITIONAL[@]:2}")

if [[ ! -f "${CA_KEY}" || ! -f "${CA_CRT}" ]]; then
  echo "CA não encontrada em ${CA_DIR}. Rode ./generate-ca.sh primeiro." >&2
  exit 1
fi

SERVICE_DIR="${SCRIPT_DIR}/${SERVICE_NAME}"
KEY_FILE="${SERVICE_DIR}/${SERVICE_NAME}.key"
CSR_FILE="${SERVICE_DIR}/${SERVICE_NAME}.csr"
CRT_FILE="${SERVICE_DIR}/${SERVICE_NAME}.crt"
P12_FILE="${SERVICE_DIR}/${SERVICE_NAME}.p12"
TRUSTSTORE_FILE="${SERVICE_DIR}/truststore.p12"

if [[ -f "${CRT_FILE}" && "${FORCE}" != "true" ]]; then
  echo "${CRT_FILE} já existe (use --force para sobrescrever). Nada a fazer."
  exit 0
fi

mkdir -p "${SERVICE_DIR}"

# Monta a lista de SAN: DNS principal + extras + (localhost/127.0.0.1, se habilitado).
# openssl aceita "DNS:x"/"IP:x" explícitos nos argumentos extras (ex: "IP:10.0.0.5"); qualquer
# argumento sem prefixo é tratado como DNS.
SAN_ENTRIES=("DNS:${PRIMARY_DNS}")
for san in "${EXTRA_SANS[@]}"; do
  if [[ "${san}" == DNS:* || "${san}" == IP:* ]]; then
    SAN_ENTRIES+=("${san}")
  else
    SAN_ENTRIES+=("DNS:${san}")
  fi
done
if [[ "${ADD_LOCALHOST}" == "true" ]]; then
  SAN_ENTRIES+=("DNS:localhost" "IP:127.0.0.1")
fi
SAN_LIST=$(IFS=,; echo "${SAN_ENTRIES[*]}")

# Config temporário só com o necessário pra CSR e assinatura pedirem/incluírem SAN - sem isso,
# "openssl req"/"openssl x509 -req" não gravam extensions por padrão.
OPENSSL_CNF="$(mktemp)"
trap 'rm -f "${OPENSSL_CNF}"' EXIT
cat > "${OPENSSL_CNF}" <<EOF
[req]
distinguished_name = req_distinguished_name
req_extensions = v3_req
prompt = no

[req_distinguished_name]
CN = ${PRIMARY_DNS}

[v3_req]
basicConstraints = CA:FALSE
keyUsage = ${KEY_USAGE}
extendedKeyUsage = ${EXTENDED_KEY_USAGE}
subjectAltName = ${SAN_LIST}
EOF

echo "=== ${SERVICE_NAME} (CN=${PRIMARY_DNS}, SAN=${SAN_LIST}) ==="

echo "Gerando chave privada (RSA ${KEY_SIZE})..."
openssl genrsa -out "${KEY_FILE}" "${KEY_SIZE}"
chmod 600 "${KEY_FILE}"

echo "Gerando CSR..."
openssl req -new -key "${KEY_FILE}" -out "${CSR_FILE}" -config "${OPENSSL_CNF}"

echo "Assinando com a CA local (válido por ${CERT_DAYS} dias)..."
openssl x509 -req \
  -in "${CSR_FILE}" \
  -CA "${CA_CRT}" -CAkey "${CA_KEY}" -CAcreateserial \
  -out "${CRT_FILE}" \
  -days "${CERT_DAYS}" \
  -"${SIGNATURE_ALG}" \
  -extfile "${OPENSSL_CNF}" -extensions v3_req

echo "Empacotando keystore PKCS12 (alias '${SERVICE_NAME}')..."
openssl pkcs12 -export \
  -in "${CRT_FILE}" -inkey "${KEY_FILE}" \
  -name "${SERVICE_NAME}" \
  -out "${P12_FILE}" \
  -password "pass:${KEYSTORE_PASSWORD}"
chmod 600 "${P12_FILE}"

echo "Empacotando truststore PKCS12 (alias '${TRUSTSTORE_ALIAS}', contém só a CA)..."
rm -f "${TRUSTSTORE_FILE}"
keytool -importcert -noprompt \
  -alias "${TRUSTSTORE_ALIAS}" \
  -file "${CA_CRT}" \
  -keystore "${TRUSTSTORE_FILE}" \
  -storepass "${KEYSTORE_PASSWORD}" \
  -storetype PKCS12 >/dev/null

echo ""
echo "OK: ${SERVICE_DIR}"
openssl x509 -in "${CRT_FILE}" -noout -subject -dates -ext subjectAltName
