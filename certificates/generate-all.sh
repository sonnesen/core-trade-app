#!/usr/bin/env bash
#
# Gera a CA (se ainda não existir) e os certificados de todos os serviços do projeto.
# Idempotente por padrão - só regenera o que ainda não existe. Passe --force pra recriar tudo
# (CA incluída - isso derruba a confiança de todos os certificados já emitidos, então só use se
# quiser mesmo recomeçar do zero).
#
# Uso:
#   ./generate-all.sh            # gera só o que estiver faltando
#   ./generate-all.sh --force    # recria CA + todos os certificados de serviço

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
FORCE_FLAG=()
if [[ "${1:-}" == "--force" ]]; then
  FORCE_FLAG=(--force)
fi

# name.local + o próprio nome do serviço, na mesma convenção usada em application.yml
# (customer-service.url: https://customers.local:8081, etc.)
SERVICES=(
  "customer-service customers.local"
  "order-service orders.local"
  "user-service users.local"
  "kong kong.local"
)

echo "### CA raiz ###"
"${SCRIPT_DIR}/generate-ca.sh" ${FORCE_FLAG[@]:-}

for entry in "${SERVICES[@]}"; do
  read -r name dns <<< "${entry}"
  echo ""
  echo "### ${name} ###"
  "${SCRIPT_DIR}/generate-service-cert.sh" "${name}" "${dns}" ${FORCE_FLAG[@]:-}
done

echo ""
echo "Todos os certificados prontos em ${SCRIPT_DIR}/<service>/"
