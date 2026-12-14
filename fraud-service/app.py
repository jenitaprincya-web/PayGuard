from __future__ import annotations

import os
from typing import Optional

from fastapi import FastAPI
from pydantic import BaseModel, Field

from bedrock_explainer import build_plain_english_explanation
from model import featurize, load_or_train, top_reasons

MODEL_PATH = os.getenv("MODEL_PATH", "model.joblib")
pipeline = load_or_train(MODEL_PATH)

app = FastAPI(title="PayGuard Fraud Scoring Service", version="0.1.0")


class ScoreRequest(BaseModel):
    eventId: str
    provider: str
    merchantId: str
    type: str = "TXN"
    status: str = "SUCCESS"
    amount: float = Field(ge=0)
    currency: str = "INR"
    latencyMs: Optional[int] = None
    errorCode: Optional[str] = None
    timestamp: str | float


class ScoreResponse(BaseModel):
    score: float
    reasons: list[str]
    explanation: Optional[str] = None


@app.get("/health")
def health():
    return {"status": "ok", "model_loaded": pipeline is not None}


@app.post("/score", response_model=ScoreResponse)
def score_transaction(request: ScoreRequest):
    payload = request.model_dump()
    features = featurize(payload)
    probability = float(pipeline.predict_proba([features])[0, 1])
    score = round(probability, 3)
    reasons = top_reasons(pipeline, features)
    explanation = (
        build_plain_english_explanation(payload, score, reasons)
        if score >= 0.8
        else None
    )
    return ScoreResponse(score=score, reasons=reasons, explanation=explanation)
