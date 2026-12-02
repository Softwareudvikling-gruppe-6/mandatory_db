terraform {
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "6.74.0"
    }
  }

  backend "s3" {
    bucket       = "mandatory-db-tfstate-635891305585"
    key          = "terraform.tfstate"
    region       = "eu-north-1"
    use_lockfile = true
  }
}

provider "aws" {
  region = "eu-north-1"
}

variable "db_password" {
  type      = string
  sensitive = true
}

variable "image_revision" {
  type    = string
  default = "local"
}

module "vpc" {
  source = "./vpc"
}

module "access" {
  source = "./access"
  vpc_id = module.vpc.id
}

data "aws_ami" "al2023" {
  most_recent = true
  owners      = ["amazon"]

  filter {
    name   = "name"
    values = ["al2023-ami-2023.*-kernel-*-x86_64"]
  }

  filter {
    name   = "virtualization-type"
    values = ["hvm"]
  }
}

resource "aws_instance" "app" {
  ami                         = data.aws_ami.al2023.id
  instance_type               = "t3.micro"
  subnet_id                   = sort(module.vpc.subnet_ids)[0]
  vpc_security_group_ids      = [module.access.security_group_id]
  user_data_replace_on_change = true
  user_data = templatefile("${path.module}/user-data.sh.tftpl", {
    backend_env = join("\n", [
      "SPRING_DATASOURCE_URL=jdbc:mysql://${module.mysql.address}:3306/mandatory_db",
      "SPRING_DATASOURCE_USERNAME=mandatory",
      "SPRING_DATASOURCE_PASSWORD=${var.db_password}",
      "SPRING_FLYWAY_USER=mandatory",
      "SPRING_FLYWAY_PASSWORD=${var.db_password}",
      "SPRING_PROFILES_ACTIVE=demo-auth",
    ])
    image_revision = var.image_revision
  })

  tags = {
    Name = "mandatory-db"
  }
}

resource "aws_eip" "app" {
  domain = "vpc"
}

resource "aws_eip_association" "app" {
  instance_id   = aws_instance.app.id
  allocation_id = aws_eip.app.id
}

output "address" {
  value = aws_eip.app.public_ip
}

module "mysql" {
  source                 = "./mysql"
  password               = var.db_password
  vpc_security_group_ids = [module.access.security_group_id]
}

module "mongo" {
  source = "./mongo"
}

moved {
  from = aws_db_instance.mysql
  to   = module.mysql.aws_db_instance.this
}
