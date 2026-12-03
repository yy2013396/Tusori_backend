#!/usr/bin/env bash
set -euo pipefail

image="${1:?image is required}"
region="${2:?region is required}"
compose_data="${3:?compose data is required}"
registry="${image%%/*}"

umask 077
install -d -m 700 /opt/tusori
cd /opt/tusori
if [[ ! -f .env || -L .env ]]; then
    echo "Create /opt/tusori/.env before deployment." >&2
    exit 1
fi
chmod 600 .env

# 비밀값은 인스턴스에서만 관리하고 배포 명령에는 포함하지 않는다.
aws ecr get-login-password --region "$region" | docker login --username AWS --password-stdin "$registry"
trap 'docker logout "$registry" >/dev/null 2>&1 || true' EXIT

printf '%s' "$compose_data" | base64 --decode > compose.next.yml
export TUSORI_IMAGE="$image"
docker compose --env-file .env -f compose.next.yml config --quiet
docker compose --env-file .env -f compose.next.yml pull api
docker compose --env-file .env -f compose.next.yml up -d --no-build --wait --wait-timeout 180
curl --fail --silent --max-time 5 http://127.0.0.1:8080/actuator/health
mv compose.next.yml compose.yml
printf 'TUSORI_IMAGE=%s\n' "$image" > release.env
echo "Deployment health check passed."
