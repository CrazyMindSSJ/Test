#!/usr/bin/env sh
set -eu

if [ -z "${SWARM_MANAGER_IP:-}" ] || [ -z "${SWARM_MANAGER_TOKEN:-}" ]; then
  echo "Set SWARM_MANAGER_IP and SWARM_MANAGER_TOKEN before running this script." >&2
  exit 2
fi

docker swarm join --token "$SWARM_MANAGER_TOKEN" "${SWARM_MANAGER_IP}:2377"
