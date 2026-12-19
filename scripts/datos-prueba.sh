#!/usr/bin/env bash
# Uso (con el sistema arrancado): ./scripts/datos-prueba.sh
# Necesita curl y jq. Para repetir la carga, antes: docker compose down -v
set -euo pipefail

cd "$(dirname "$0")/.."

leer_env() {
  [ -f .env ] && grep -E "^$1=" .env | tail -n 1 | cut -d= -f2- || true
}

for herramienta in curl jq; do
  command -v "$herramienta" >/dev/null || { echo "Falta $herramienta" >&2; exit 1; }
done

PUERTO="$(leer_env GATEWAY_PORT)"
GATEWAY_URL="${GATEWAY_URL:-http://localhost:${PUERTO:-8080}}"
PARKING_API_KEY="${PARKING_API_KEY:-$(leer_env PARKING_API_KEY)}"
API="$GATEWAY_URL/api/v1"
CLAVE="secreto123"

[ -n "$PARKING_API_KEY" ] || { echo "Falta PARKING_API_KEY (en .env o como variable)" >&2; exit 1; }

llamar() {
  local metodo="$1" ruta="$2" cuerpo="$3"; shift 3
  local cabeceras=() c
  for c in "$@"; do cabeceras+=(-H "$c"); done
  [ -n "$cuerpo" ] && cabeceras+=(-H "Content-Type: application/json" -d "$cuerpo")
  local salida estado
  salida="$(curl -sS -X "$metodo" "$API$ruta" -w '\n%{http_code}' ${cabeceras[@]+"${cabeceras[@]}"})"
  estado="${salida##*$'\n'}"
  salida="${salida%$'\n'*}"
  if [ "${estado:0:1}" != "2" ]; then
    echo "ERROR $estado en $metodo $ruta: $salida" >&2
    exit 1
  fi
  printf '%s' "$salida"
}

fecha() { jq -rn --argjson d "$1" --arg h "$2" 'now + $d * 86400 | localtime | strftime("%Y-%m-%dT" + $h + ":00")'; }

registrar() {
  local cuerpo
  cuerpo="$(jq -n --arg u "$1" --arg p "$CLAVE" --arg r "$2" --arg n "$3" --arg nr "${4:-}" \
    '{username: $u, password: $p, rol: $r, nombre: $n} + (if $nr == "" then {} else {numeroRegistro: $nr} end)')"
  llamar POST /clinica/auth/register "$cuerpo" | jq -r .accessToken
}

echo "Gateway: $GATEWAY_URL"
curl -sS -o /dev/null "$GATEWAY_URL/docs/clinica/v3/api-docs" || { echo "La gateway no responde" >&2; exit 1; }

ya_hay="$(curl -sS -o /dev/null -w '%{http_code}' -X POST "$API/clinica/auth/login" \
  -H "Content-Type: application/json" -d "{\"username\":\"luis\",\"password\":\"$CLAVE\"}")"
if [ "$ya_hay" = "200" ]; then
  echo "Los datos de prueba ya estan cargados. No se hace nada."
  exit 0
fi

echo "Usuarios..."
T_LUIS="$(registrar luis MEDICO "Luis Pérez" MED-001)"
T_PABLO="$(registrar pablo MEDICO "Pablo Fernández" MED-002)"
T_MARTA="$(registrar marta ENFERMERO "Marta Gil")"
T_ANA="$(registrar ana PACIENTE "Ana López")"
T_CARLOS="$(registrar carlos PACIENTE "Carlos Menéndez")"
T_LUCIA="$(registrar lucia PACIENTE "Lucía Álvarez")"

profesionales="$(llamar GET /clinica/profesional "" "Authorization: Bearer $T_LUIS")"
id_profesional() { jq -r --arg n "$1" '.[] | select(.nombre == $n) | .id' <<<"$profesionales"; }
P_LUIS="$(id_profesional "Luis Pérez")"
P_PABLO="$(id_profesional "Pablo Fernández")"
P_MARTA="$(id_profesional "Marta Gil")"

id_paciente() { llamar GET /clinica/paciente/me "" "Authorization: Bearer $1" | jq -r .id; }
PAC_ANA="$(id_paciente "$T_ANA")"
PAC_CARLOS="$(id_paciente "$T_CARLOS")"
PAC_LUCIA="$(id_paciente "$T_LUCIA")"

echo "Nominas..."
nomina() { llamar POST /clinica/nomina "{\"dineroAlMes\": $2, \"profesionalId\": $1}" "Authorization: Bearer $T_LUIS" >/dev/null; }
nomina "$P_LUIS" 3200.00
nomina "$P_PABLO" 3050.50
nomina "$P_MARTA" 1900.00

echo "Citas..."
cita() { llamar POST /clinica/cita "{\"profesionalId\": $2, \"fecha\": \"$(fecha "$3" "$4")\"}" "Authorization: Bearer $1" >/dev/null; }
cita "$T_ANA" "$P_LUIS" 2 "09:30"
cita "$T_ANA" "$P_MARTA" 9 "12:00"
cita "$T_CARLOS" "$P_LUIS" 3 "10:15"
cita "$T_CARLOS" "$P_PABLO" 15 "17:00"
cita "$T_LUCIA" "$P_PABLO" 5 "11:45"

echo "Tratamientos..."
tratamiento() {
  llamar POST /clinica/tratamiento "$(jq -n --arg n "$2" --argjson p "$3" --arg e "$4" '{nombre: $n, pacienteId: $p, estado: $e}')" \
    "Authorization: Bearer $1" >/dev/null
}
tratamiento "$T_LUIS" "Fisioterapia de rodilla" "$PAC_ANA" EN_CURSO
tratamiento "$T_LUIS" "Antibiótico 7 días" "$PAC_CARLOS" FINALIZADO
tratamiento "$T_PABLO" "Control de tensión" "$PAC_LUCIA" EN_CURSO
tratamiento "$T_MARTA" "Curas de herida" "$PAC_ANA" PARADO

echo "Coches..."
coche() { llamar POST /clinica/profesional/coche "{\"matricula\": \"$2\"}" "Authorization: Bearer $1" >/dev/null; }
coche "$T_LUIS" 1234ABC
coche "$T_LUIS" 5678DEF
coche "$T_PABLO" 2468JKL
coche "$T_MARTA" 1357MNP

echo "Parking..."
barrera() { llamar POST "$1" "$2" "X-API-Key: $PARKING_API_KEY" >/dev/null; }
barrera /parking/estancia "{\"matricula\": \"1357MNP\", \"horaLlegada\": \"$(fecha -1 "08:00")\", \"horaSalida\": \"$(fecha -1 "15:10")\"}"
barrera /parking/estancia '{"matricula": "2468JKL"}'
barrera /parking/estancia/sale '{"matricula": "2468JKL"}'
barrera /parking/estancia '{"matricula": "5678DEF"}'

cat <<FIN

Datos de prueba cargados. Contraseña de todos los usuarios: $CLAVE

  Usuario           Rol        Nombre            Coches
  luis              MEDICO     Luis Pérez        1234ABC, 5678DEF (dentro)
  pablo             MEDICO     Pablo Fernández   2468JKL
  marta             ENFERMERO  Marta Gil         1357MNP
  ana               PACIENTE   Ana López
  carlos            PACIENTE   Carlos Menéndez
  lucia             PACIENTE   Lucía Álvarez

Ademas: 3 nominas, 5 citas, 4 tratamientos y 3 estancias en el parking.
FIN
