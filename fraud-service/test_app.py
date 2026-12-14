from fastapi.testclient import TestClient

from app import app

client = TestClient(app)


def test_health():
    res = client.get("/health")
    assert res.status_code == 200
    assert res.json()["status"] == "ok"


def test_low_risk_transaction_not_flagged():
    res = client.post("/score", json={
        "eventId": "11111111-1111-1111-1111-111111111111",
        "provider": "CARD_GW",
        "merchantId": "M-1042",
        "type": "TXN",
        "status": "SUCCESS",
        "amount": 1200.0,
        "currency": "INR",
        "latencyMs": 140,
        "timestamp": "2026-12-10T09:30:00Z",
    })
    assert res.status_code == 200
    body = res.json()
    assert body["score"] < 0.8


def test_high_value_late_night_transaction_flagged_with_explanation():
    # 20:00 UTC is 01:30 AM IST (late night)
    res = client.post("/score", json={
        "eventId": "22222222-2222-2222-2222-222222222222",
        "provider": "UPI_X",
        "merchantId": "M-1042",
        "type": "TXN",
        "status": "SUCCESS",
        "amount": 95000.0,
        "currency": "INR",
        "latencyMs": 1900,
        "timestamp": "2026-12-10T20:00:00Z",
    })
    assert res.status_code == 200
    body = res.json()
    assert body["score"] >= 0.8
    assert len(body["reasons"]) >= 1
    assert body["explanation"] is not None
