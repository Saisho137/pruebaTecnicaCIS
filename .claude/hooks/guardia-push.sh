#!/usr/bin/env bash
# Hook PreToolUse(Bash) de Claude Code: bloquea un `git push` si
#   1. gitleaks detecta secretos en los commits que se van a subir, o
#   2. la rama toca service/ y `mvn -B verify` falla.
# Exit 2 bloquea la llamada y entrega stderr al agente. Falla cerrado: sin Docker no hay push.
# Limitación conocida: valida HEAD; un `git push origin <otra-rama>` se valida contra la rama actual.
set -uo pipefail

GITLEAKS_IMAGE="ghcr.io/gitleaks/gitleaks:v8.30.1"

cmd=$(jq -r '.tool_input.command // ""')

# Solo actúa si `git push` es un comando (inicio de línea o tras ; & | ( ), no texto dentro de un mensaje.
if ! grep -Eq '(^|[;&|(])[[:space:]]*git([[:space:]]+-C[[:space:]]+[^[:space:]]+)?[[:space:]]+push([[:space:]]|$)' <<<"$cmd"; then
  exit 0
fi

bloquear() {
  printf 'Push bloqueado por .claude/hooks/guardia-push.sh: %b\n' "$*" >&2
  exit 2
}

root=$(git -C "${CLAUDE_PROJECT_DIR:-.}" rev-parse --show-toplevel) || bloquear "no se encontró el repositorio git."
cd "$root" || exit 2

# Commits que se van a subir: desde el upstream de la rama o, si no tiene, desde origin/main.
if base=$(git rev-parse --abbrev-ref --symbolic-full-name '@{u}' 2>/dev/null); then
  :
else
  git fetch -q origin main 2>/dev/null
  base="origin/main"
fi
# SHAs explícitos: el contenedor puede ver una copia cacheada de los archivos de refs (Docker Desktop).
rango="$(git rev-parse "$base")..$(git rev-parse HEAD)"
commits=$(git rev-list --count "$rango")
[ "$commits" -eq 0 ] && exit 0

# 1. Secretos
if ! docker info >/dev/null 2>&1; then
  bloquear "Docker no está disponible y gitleaks corre en un contenedor. Arranca Docker y reintenta."
fi
if ! salida=$(docker run --rm -v "$root:/repo" "$GITLEAKS_IMAGE" git /repo \
  --log-opts="$rango" --redact --no-banner 2>&1); then
  bloquear "gitleaks encontró posibles secretos en $rango:\n$salida\nSaca el secreto de los commits (reescribe la rama local) y rota la credencial antes de subir."
fi
# gitleaks responde "no leaks" con exit 0 aunque no haya podido leer el repo (montaje vacío, worktree).
# Se exige que haya escaneado al menos los commits con líneas agregadas (no cuenta merges ni borrados).
esperados=$(git log --no-merges --numstat --format='@%H' "$rango" |
  awk '/^@/ { c = $0; next } NF == 3 && $1 != "-" && $1 > 0 && !(c in v) { v[c] = 1; n++ } END { print n + 0 }')
escaneados=$(sed -nE 's/.*[^0-9]([0-9]+) commits scanned.*/\1/p' <<<"$salida" | tail -n 1)
if [ "${escaneados:-0}" -lt "$esperados" ]; then
  bloquear "gitleaks escaneó ${escaneados:-0} de $esperados commits con cambios de $rango; no se puede confirmar que no haya secretos. ¿Docker comparte la ruta $root?\n$salida"
fi

# 2. Build y pruebas, solo si la rama toca el servicio
if git diff --quiet "${rango/../...}" -- service/; then
  exit 0
fi
log=$(mktemp "${TMPDIR:-/tmp}/guardia-push.XXXXXX")
if [ -x service/mvnw ]; then mvn_cmd=(./mvnw); else mvn_cmd=(mvn); fi
# Colima: Ryuk (Testcontainers) no puede montar el socket del host; se usa el de la VM.
if [ -z "${TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE:-}" ] \
  && docker context inspect --format '{{.Endpoints.docker.Host}}' 2>/dev/null | grep -q '\.colima/'; then
  export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
fi
if ! (cd service && "${mvn_cmd[@]}" -B -q verify) >"$log" 2>&1; then
  bloquear "\`${mvn_cmd[*]} -B verify\` falló en service/. Últimas líneas:\n$(tail -n 40 "$log")\nLog completo: $log"
fi
rm -f "$log"
exit 0
