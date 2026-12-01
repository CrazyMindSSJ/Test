#!/usr/bin/env sh
set -eu

: "${JWT_SECRET_ARN:?Set JWT_SECRET_ARN to the Secrets Manager ARN}"
: "${DATABASE_CREDENTIALS_SECRET_ARN:?Set DATABASE_CREDENTIALS_SECRET_ARN to the Secrets Manager ARN}"

aws secretsmanager get-secret-value \
  --secret-id "$JWT_SECRET_ARN" \
  --query SecretString \
  --output text |
  docker secret create jwt_secret -

aws secretsmanager get-secret-value \
  --secret-id "$DATABASE_CREDENTIALS_SECRET_ARN" \
  --query SecretString \
  --output text |
  jq -er '.password' |
  docker secret create db_password -
