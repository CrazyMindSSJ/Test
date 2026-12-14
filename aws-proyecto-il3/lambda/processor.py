import json
import logging

logger = logging.getLogger()
logger.setLevel(logging.INFO)

PROCESSED_IDS = set()

def lambda_handler(event, context):
    batch_item_failures = []

    for record in event.get("Records", []):
        message_id = record.get("messageId")
        try:
            if message_id in PROCESSED_IDS:
                logger.info(f"Mensaje duplicado omitido: {message_id}")
                continue

            payload = json.loads(record.get("body", "{}"))
            if payload.get("force_error") is True:
                raise RuntimeError("Error simulado para probar reintentos y DLQ")

            logger.info(f"Procesando orden {payload.get('order_id')} (msg={message_id})")
            PROCESSED_IDS.add(message_id)

        except Exception as exc:
            logger.error(f"Fallo en mensaje {message_id}: {exc}")
            batch_item_failures.append({"itemIdentifier": message_id})

    return {"batchItemFailures": batch_item_failures}