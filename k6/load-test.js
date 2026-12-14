import http from "k6/http";
import crypto from "k6/crypto";
import { check } from "k6";

export const options = {
  scenarios: {
    webhooks_load: {
      executor: "constant-arrival-rate",
      rate: 500,
      timeUnit: "1s",
      duration: "30s",
      preAllocatedVUs: 50,
      maxVUs: 200,
    },
  },
  thresholds: {
    http_req_duration: ["p(95)<200"],
    http_req_failed: ["rate<0.01"],
  },
};

const API_URL = __ENV.API_URL || "http://localhost:8080";
const UPI_SECRET = __ENV.PAYGUARD_WEBHOOK_SECRET_UPI || "";

export default function () {
  const ts = Math.floor(Date.now() / 1000);
  const eventId = `${crypto.sha256(`${__VU}-${__ITER}-${Date.now()}`, "hex").slice(0, 8)}-1111-4111-8111-111111111111`;
  const payload = JSON.stringify({
    event_id: eventId,
    merchant_id: "M-1042",
    event_type: "TXN",
    status: "SUCCESS",
    amount: 450.0,
    latency_ms: 110,
    timestamp: new Date().toISOString(),
  });
  const sig = crypto.hmac("sha256", UPI_SECRET, `${ts}.${payload}`, "hex");

  const res = http.post(`${API_URL}/v1/webhooks/upi`, payload, {
    headers: {
      "Content-Type": "application/json",
      "X-Signature": sig,
      "X-Timestamp": String(ts),
    },
  });

  check(res, { "status is 200": (r) => r.status === 200 });
}
