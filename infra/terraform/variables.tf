variable "aws_region" {
  type    = string
  default = "ap-south-1"
}

variable "environment" {
  type    = string
  default = "dev"
}

variable "vpc_subnet_ids" {
  type    = list(string)
  default = []
}

variable "rds_security_group_ids" {
  type    = list(string)
  default = []
}
