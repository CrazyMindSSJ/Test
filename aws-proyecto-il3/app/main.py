import os
import json
import boto3
from flask import Flask, request, jsonify

app = Flask(__name__)
sqs = boto3.client("sqs", region_name=os.getenv("AWS_REGION", "us-east-1"))
QUEUE_URL = os.getenv("SQS_QUEUE_URL", "")


@app.route("/health", methods=["GET"])
def health():
    return jsonify({"status": "healthy"}), 200


@app.route("/orders", methods=["POST"])
def create_order():
    data = request.get_json(silent=True) or {}
    if "order_id" not in data:
        return jsonify({"error": "order_id requerido"}), 400
    if not QUEUE_URL:
        return jsonify({"error": "SQS_QUEUE_URL no configurada"}), 503

    sqs.send_message(QueueUrl=QUEUE_URL, MessageBody=json.dumps(data))
    return jsonify({"message": "Orden encolada", "order_id": data["order_id"]}), 202


if __name__ == "__main__":
    app.run(host="0.0.0.0", port=8080)
