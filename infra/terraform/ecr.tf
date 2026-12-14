resource "aws_ecr_repository" "api" {
  name                 = "payguard-api"
  image_tag_mutability = "MUTABLE"
  image_scanning_configuration {
    scan_on_push = true
  }
}

resource "aws_ecr_repository" "fraud_service" {
  name                 = "payguard-fraud-service"
  image_tag_mutability = "MUTABLE"
  image_scanning_configuration {
    scan_on_push = true
  }
}
