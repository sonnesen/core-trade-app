#!/usr/bin/env bash
#
# Gera a CA raiz usada para assinar todos os certificados de serviço do projeto
# (certificates/<service>/<service>.crt). Idempotente por padrão: se ca.key/ca.crt já
# existirem, não faz nada - use --force para recriar do zero (isso invalida TODOS os
# certificados de serviço já emitidos por essa CA, já que o truststore.p12 de cada
# serviço confia especificamente no ca.crt atual).
#
# Valores customizáveis (validade, tamanho de chave, CN da CA, etc.) vêm de
# certificates/certs.properties, se existir - qualquer chave ausente (ou o arquivo inteiro
# ausente) cai no valor padrão atual, definido logo abaixo.
#
# Uso:
#   ./generate-ca.sh            # gera só se não existir
#   ./generate-ca.sh --force    # força recriação (regenerar tudo com generate-all.sh depois)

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

: "${CA_DAYS:=365}"
: "${KEY_SIZE:=2048}"
: "${SIGNATURE_ALG:=sha256}"
: "${CA_SUBJECT_CN:=RootCA-MTLS-Project}"
CA_SUBJECT="/CN=${CA_SUBJECT_CN}"

FORCE=false
if [[ "${1:-}" == "--force" ]]; then
  FORCE=true
fi

mkdir -p "${CA_DIR}"

if [[ -f "${CA_KEY}" && -f "${CA_CRT}" && "${FORCE}" != "true" ]]; then
  echo "CA já existe em ${CA_DIR} (use --force para recriar). Nada a fazer."
  openssl x509 -in "${CA_CRT}" -noout -subject -dates
  exit 0
fi

if [[ "${FORCE}" == "true" ]]; then
  echo "--force: removendo CA existente (isso invalida os certificados de serviço já emitidos)."
  rm -f "${CA_KEY}" "${CA_CRT}" "${CA_DIR}/ca.srl"
fi

echo "Gerando chave privada da CA (RSA ${KEY_SIZE})..."
openssl genrsa -out "${CA_KEY}" "${KEY_SIZE}"
chmod 600 "${CA_KEY}"

echo "Gerando certificado autoassinado da CA (válido por ${CA_DAYS} dias)..."
openssl req -x509 -new -nodes \
  -key "${CA_KEY}" \
  -"${SIGNATURE_ALG}" \
  -days "${CA_DAYS}" \
  -subj "${CA_SUBJECT}" \
  -out "${CA_CRT}"

echo ""
echo "CA gerada em ${CA_DIR}:"
openssl x509 -in "${CA_CRT}" -noout -subject -issuer -dates
