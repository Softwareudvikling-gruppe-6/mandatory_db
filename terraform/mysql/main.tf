variable "password" {
  type      = string
  sensitive = true
}

variable "vpc_security_group_ids" {
  type = list(string)
}

resource "aws_db_instance" "this" {
  identifier             = "mandatory-db"
  engine                 = "mysql"
  engine_version         = "9.7.4"
  instance_class         = "db.t4g.micro"
  allocated_storage      = 20
  db_name                = "mandatory_db"
  username               = "mandatory"
  password               = var.password
  publicly_accessible    = true
  skip_final_snapshot    = true
  vpc_security_group_ids = var.vpc_security_group_ids
}

output "address" {
  value = aws_db_instance.this.address
}
