from __future__ import annotations

import math
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Any

import joblib
import numpy as np
from sklearn.linear_model import LogisticRegression
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import StandardScaler

FEATURE_NAMES = [
    "log_amount",
    "is_high_amount",
    "is_very_high_amount",
    "is_late_night",
    "is_failed",
    "high_latency",
    "is_upi",
]

REASON_LABELS = {
    "log_amount": "elevated_amount_magnitude",
    "is_high_amount": "amount_above_10k_threshold",
    "is_very_high_amount": "amount_above_50k_threshold",
    "is_late_night": "late_night_activity",
    "is_failed": "failed_transaction_signal",
    "high_latency": "elevated_gateway_latency",
    "is_upi": "upi_instant_rail_exposure",
}

IST = timezone(timedelta(hours=5, minutes=30))


def featurize(event: dict[str, Any]) -> list[float]:
    amount = float(event.get("amount") or 0.0)
    latency_ms = float(event.get("latencyMs") or 0.0)
    status = str(event.get("status") or "SUCCESS").upper()
    provider = str(event.get("provider") or "").upper()
    ts_raw = event.get("timestamp")

    hour_ist = 12

    if ts_raw:
        try:
            if isinstance(ts_raw, (int, float)):
                dt = datetime.fromtimestamp(
                    float(ts_raw),
                    tz=timezone.utc
                )
            else:
                ts_str = str(ts_raw).replace("Z", "+00:00")
                dt = datetime.fromisoformat(ts_str)

                if dt.tzinfo is None:
                    dt = dt.replace(tzinfo=timezone.utc)

            hour_ist = dt.astimezone(IST).hour

        except (ValueError, OverflowError, OSError, TypeError):
            hour_ist = 12

    is_night = 1.0 if (hour_ist >= 23 or hour_ist <= 5) else 0.0

    return [
        math.log1p(max(amount, 0.0)),
        1.0 if amount > 10_000 else 0.0,
        1.0 if amount > 50_000 else 0.0,
        is_night,
        1.0 if status == "FAILED" else 0.0,
        1.0 if latency_ms > 1500 else 0.0,
        1.0 if "UPI" in provider else 0.0,
    ]


def train_and_save_model(model_path: str | Path = "model.joblib") -> Pipeline:
    rng = np.random.default_rng(42)
    n_samples = 2500
    rows = []
    labels = []

    for _ in range(n_samples):
        is_fraud_case = rng.random() < 0.25

        if is_fraud_case:
            amount = float(rng.uniform(35_000, 150_000))
            night = 1.0 if rng.random() < 0.78 else 0.0
            failed = 1.0 if rng.random() < 0.40 else 0.0
            latency = float(rng.uniform(800, 3500))
            upi = 1.0 if rng.random() < 0.65 else 0.0
        else:
            amount = float(rng.uniform(50, 18_000))
            night = 1.0 if rng.random() < 0.10 else 0.0
            failed = 1.0 if rng.random() < 0.06 else 0.0
            latency = float(rng.uniform(80, 900))
            upi = 1.0 if rng.random() < 0.55 else 0.0

        features = [
            math.log1p(amount),
            1.0 if amount > 10_000 else 0.0,
            1.0 if amount > 50_000 else 0.0,
            night,
            failed,
            1.0 if latency > 1500 else 0.0,
            upi,
        ]

        rows.append(features)
        labels.append(1 if is_fraud_case else 0)

    x_train = np.array(rows, dtype=float)
    y_train = np.array(labels, dtype=int)

    pipeline = Pipeline([
        ("scaler", StandardScaler()),
        ("clf", LogisticRegression(C=1.0, max_iter=500, random_state=42)),
    ])

    pipeline.fit(x_train, y_train)
    joblib.dump(pipeline, model_path)

    return pipeline


def load_or_train(model_path: str | Path = "model.joblib") -> Pipeline:
    path = Path(model_path)

    if path.exists():
        return joblib.load(path)

    return train_and_save_model(path)


def top_reasons(
    pipeline: Pipeline,
    features: list[float],
    limit: int = 3
) -> list[str]:

    scaler: StandardScaler = pipeline.named_steps["scaler"]
    clf: LogisticRegression = pipeline.named_steps["clf"]

    scaled = scaler.transform([features])[0]
    contributions = scaled * clf.coef_[0]

    ranked = sorted(
        zip(FEATURE_NAMES, contributions, features),
        key=lambda item: item[1],
        reverse=True,
    )

    reasons = [
        REASON_LABELS[name]
        for name, contrib, raw_val in ranked
        if contrib > 0 and raw_val > 0
    ][:limit]

    return reasons or ["anomalous_transaction_profile"]