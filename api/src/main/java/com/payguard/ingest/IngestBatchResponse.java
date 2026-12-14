package com.payguard.ingest;

public record IngestBatchResponse(
        int accepted,
        int duplicates
) {
}
