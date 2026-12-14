import main


def test_health():
    client = main.app.test_client()
    res = client.get("/health")
    assert res.status_code == 200
    assert res.get_json()["status"] == "healthy"


def test_order_validation():
    client = main.app.test_client()
    res = client.post("/orders", json={})
    assert res.status_code == 400


def test_order_requires_queue_configuration(monkeypatch):
    monkeypatch.setattr(main, "QUEUE_URL", "")
    client = main.app.test_client()

    res = client.post("/orders", json={"order_id": "demo-001"})

    assert res.status_code == 503
    assert res.get_json()["error"] == "SQS_QUEUE_URL no configurada"


def test_order_is_sent_to_sqs(monkeypatch):
    sent = {}

    def fake_send_message(**kwargs):
        sent.update(kwargs)

    monkeypatch.setattr(main, "QUEUE_URL", "https://sqs.example.test/orders")
    monkeypatch.setattr(main.sqs, "send_message", fake_send_message)
    client = main.app.test_client()

    res = client.post("/orders", json={"order_id": "demo-001"})

    assert res.status_code == 202
    assert sent["QueueUrl"] == "https://sqs.example.test/orders"
    assert '"order_id": "demo-001"' in sent["MessageBody"]
