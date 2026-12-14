from __future__ import annotations

import logging
import os
from typing import Any

import boto3

logger = logging.getLogger(__name__)


def build_plain_english_explanation(
    event: dict[str, Any],
    score: float,
    reasons: list[str],
) -> str:
    if os.getenv("BEDROCK_ENABLED", "false").lower() == "true":
        try:
            return _invoke_bedrock(event, score, reasons)
        except Exception as exc:
            logger.warning("Bedrock explanation failed; falling back to local summary: %s", exc)

    amount = event.get("amount", 0)
    currency = event.get("currency", "INR")
    provider = event.get("provider", "UNKNOWN")
    readable = ", ".join(r.replace("_", " ") for r in reasons)
    return (
        f"Flagged {provider} transaction of {currency} {amount} with risk score {score:.2f} "
        f"due to: {readable}."
    )


def _invoke_bedrock(event: dict[str, Any], score: float, reasons: list[str]) -> str:
    region = os.getenv("AWS_REGION", "ap-south-1")
    model_id = os.getenv("BEDROCK_MODEL_ID", "anthropic.claude-3-haiku-20240307-v1:0")
    client = boto3.client("bedrock-runtime", region_name=region)

    prompt = (
        "In 2 concise sentences for a payments support agent, explain why this transaction was flagged. "
        f"Provider={event.get('provider')}, Amount={event.get('currency', 'INR')} {event.get('amount')}, "
        f"Status={event.get('status')}, Timestamp={event.get('timestamp')}, "
        f"FraudScore={score:.3f}, Signals={', '.join(reasons)}."
    )

    response = client.converse(
        modelId=model_id,
        messages=[{"role": "user", "content": [{"text": prompt}]}],
        inferenceConfig={"maxTokens": 120, "temperature": 0.2},
    )
    return response["output"]["message"]["content"][0]["text"].strip()
