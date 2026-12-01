import json
import logging

logger = logging.getLogger()
logger.setLevel(logging.INFO)


def lambda_handler(event, context):
    failures = []

    for record in event.get("Records", []):
        message_id = record.get("messageId", "unknown")
        try:
            message = json.loads(record["body"])
            if not isinstance(message.get("solicitudId"), int):
                raise ValueError("solicitudId must be an integer")
            if not message.get("comuna") or not message.get("tipoBasura"):
                raise ValueError("comuna and tipoBasura are required")
            logger.info(
                "Processed solicitud event id=%s comuna=%s tipo=%s",
                message["solicitudId"],
                message["comuna"],
                message["tipoBasura"],
            )
        except (KeyError, TypeError, ValueError, json.JSONDecodeError):
            logger.exception("Could not process SQS message id=%s", message_id)
            failures.append({"itemIdentifier": message_id})

    return {"batchItemFailures": failures}
