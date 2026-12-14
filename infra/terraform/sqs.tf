resource "aws_sqs_queue" "payment_events_dlq" {
  name                      = "payguard-${var.environment}-payment-events-dlq"
  message_retention_seconds = 1209600
}

resource "aws_sqs_queue" "payment_events" {
  name = "payguard-${var.environment}-payment-events"
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.payment_events_dlq.arn
    maxReceiveCount     = 3
  })
}

resource "aws_sqs_queue" "alerts_dlq" {
  name                      = "payguard-${var.environment}-alerts-dlq"
  message_retention_seconds = 1209600
}

resource "aws_sqs_queue" "alerts" {
  name = "payguard-${var.environment}-alerts"
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.alerts_dlq.arn
    maxReceiveCount     = 3
  })
}
