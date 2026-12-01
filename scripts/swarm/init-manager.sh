#!/usr/bin/env sh
set -eu

if [ "$#" -ne 1 ]; then
  echo "Usage: $0 <advertise-ip>" >&2
  exit 2
fi

docker swarm init --advertise-addr "$1"
echo "Worker join token (share only with trusted worker nodes):"
docker swarm join-token worker -q
