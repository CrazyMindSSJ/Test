import base64
import hashlib
import hmac
import json
import logging
import os
import time

import boto3

logger = logging.getLogger()
logger.setLevel(logging.INFO)

_secrets = boto3.client("secretsmanager")
_cached_secret = None


def _secret():
    global _cached_secret
    if _cached_secret is None:
        response = _secrets.get_secret_value(SecretId=os.environ["JWT_SECRET_ARN"])
        _cached_secret = response["SecretString"].encode("utf-8")
    return _cached_secret


def _decode_segment(segment):
    padding = "=" * (-len(segment) % 4)
    return base64.urlsafe_b64decode(segment + padding)


def _is_valid(token, secret):
    if len(token) > 8192:
        return False
    header_part, payload_part, signature_part = token.split(".")
    header = json.loads(_decode_segment(header_part))
    claims = json.loads(_decode_segment(payload_part))
    if header.get("alg") != "HS256" or not isinstance(claims.get("sub"), str) or not claims["sub"]:
        return False
    if int(claims.get("exp", 0)) <= int(time.time()):
        return False
    if "nbf" in claims and int(claims["nbf"]) > int(time.time()):
        return False

    signing_input = f"{header_part}.{payload_part}".encode("ascii")
    expected = hmac.new(secret, signing_input, hashlib.sha256).digest()
    supplied = _decode_segment(signature_part)
    return hmac.compare_digest(expected, supplied)


def lambda_handler(event, context):
    headers = event.get("headers") or {}
    authorization = next(
        (value for key, value in headers.items() if key.lower() == "authorization"),
        "",
    )
    if not authorization.startswith("Bearer "):
        return {"isAuthorized": False}

    secret = _secret()
    try:
        token = authorization[7:]
        valid = _is_valid(token, secret)
    except (ValueError, TypeError, KeyError, UnicodeDecodeError):
        valid = False

    if not valid:
        logger.info("API Gateway rejected an invalid bearer token")
        return {"isAuthorized": False}

    claims = json.loads(_decode_segment(authorization[7:].split(".")[1]))
    return {
        "isAuthorized": True,
        "context": {"subject": claims["sub"]},
    }
