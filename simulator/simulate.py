import hashlib
import hmac
import json
import os
import random
import time
import urllib.error
import urllib.request
import uuid
from datetime import datetime, timezone

API_URL = os.getenv("API_URL", "http://localhost:8080")
UPI_SECRET = os.environ["PAYGUARD_WEBHOOK_SECRET_UPI"]
CARD_SECRET = os.environ["PAYGUARD_WEBHOOK_SECRET_CARD"]


def sign_and_send(provider: str, secret: str, payload: dict, tamper: bool = False):
    body = json.dumps(payload)
    ts = int(time.time())
    sig = hmac.new(secret.encode(), f"{ts}.{body}".encode(), hashlib.sha256).hexdigest()
    wire_body = body.replace("95000", "1") if tamper else body
    req = urllib.request.Request(
        f"{API_URL}/v1/webhooks/{provider}",
        data=wire_body.encode(),
        headers={
            "Content-Type": "application/json",
            "X-Signature": sig,
            "X-Timestamp": str(ts),
        },
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=5) as resp:
            return resp.status, json.loads(resp.read().decode())
    except urllib.error.HTTPError as err:
        return err.code, err.read().decode()


def run_demo():
    print("1) Sending 20 normal UPI & Card transactions (~95-98% success)...")
    for i in range(20):
        status = "FAILED" if i == 19 else "SUCCESS"
        if i % 2 == 0:
            code, res = sign_and_send("upi", UPI_SECRET, {
                "event_id": str(uuid.uuid4()),
                "merchant_id": "M-1042",
                "event_type": "TXN",
                "status": status,
                "amount": round(random.uniform(150, 4500), 2),
                "latency_ms": random.randint(90, 320),
                "error_code": "BANK_TIMEOUT" if status == "FAILED" else None,
                "timestamp": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
            })
        else:
            code, res = sign_and_send("card", CARD_SECRET, {
                "eventId": str(uuid.uuid4()),
                "merchantId": "M-2001",
                "kind": "PAYMENT",
                "state": "CAPTURED" if status == "SUCCESS" else "DECLINED",
                "amountPaise": random.randint(25000, 300000),
                "latencyMs": random.randint(120, 450),
                "occurredAt": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
            })
        print(f"   [{i + 1}] HTTP {code} -> {res}")

    print("2) Simulating provider outage alert...")
    code, res = sign_and_send("upi", UPI_SECRET, {
        "event_id": str(uuid.uuid4()),
        "merchant_id": "M-1042",
        "event_type": "ALERT",
        "status": "FAILED",
        "amount": 0,
        "latency_ms": 4200,
        "error_code": "UPI_SWITCH_OUTAGE",
        "timestamp": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
    })
    print(f"   Alert -> HTTP {code} -> {res}")

    print("3) Sending high-value late-night transaction (Rs 95,000)...")
    code, res = sign_and_send("upi", UPI_SECRET, {
        "event_id": str(uuid.uuid4()),
        "merchant_id": "M-1042",
        "event_type": "TXN",
        "status": "SUCCESS",
        "amount": 95000.00,
        "latency_ms": 1850,
        "timestamp": "2026-12-10T20:00:00Z",
    })
    print(f"   High-value txn -> HTTP {code} -> {res}")

    print("4) Sending tampered webhook (expect 401)...")
    code, res = sign_and_send("upi", UPI_SECRET, {
        "event_id": str(uuid.uuid4()),
        "merchant_id": "M-1042",
        "event_type": "TXN",
        "status": "SUCCESS",
        "amount": 95000.00,
        "timestamp": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
    }, tamper=True)
    print(f"   Tampered webhook -> HTTP {code} -> {res}")


if __name__ == "__main__":
    run_demo()
