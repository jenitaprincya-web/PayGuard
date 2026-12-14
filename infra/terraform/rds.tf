resource "aws_db_subnet_group" "payguard" {
  count      = length(var.vpc_subnet_ids) > 0 ? 1 : 0
  name       = "payguard-${var.environment}-db-subnets"
  subnet_ids = var.vpc_subnet_ids
}

resource "aws_db_instance" "payguard" {
  identifier                  = "payguard-${var.environment}-postgres"
  engine                      = "postgres"
  engine_version              = "16.4"
  instance_class              = "db.t4g.micro"
  allocated_storage           = 20
  storage_encrypted           = true
  db_name                     = "payguard"
  username                    = "payguard"
  manage_master_user_password = true
  skip_final_snapshot         = true
  db_subnet_group_name        = length(var.vpc_subnet_ids) > 0 ? aws_db_subnet_group.payguard[0].name : null
  vpc_security_group_ids      = var.rds_security_group_ids
}
