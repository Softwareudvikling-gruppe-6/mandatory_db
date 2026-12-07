terraform {
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "6.74.0"
    }
    neo4jaura = {
      source  = "neo4j-labs/neo4jaura"
      version = "1.2.0"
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

variable "app_db_password" {
  type      = string
  sensitive = true
}

variable "backup_db_password" {
  type      = string
  sensitive = true
}

variable "admin_db_password" {
  type      = string
  sensitive = true
}

variable "readonly_db_password" {
  type      = string
  sensitive = true
}

variable "restricted_db_password" {
  type      = string
  sensitive = true
}

variable "image_tag" {
  type = string
}

variable "openrouter_api_key" {
  type      = string
  sensitive = true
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
}

resource "aws_instance" "app" {
  ami                         = data.aws_ami.al2023.id
  instance_type               = "t3.micro"
  subnet_id                   = sort(module.vpc.subnet_ids)[0]
  vpc_security_group_ids      = [module.access.security_group_id]
  associate_public_ip_address = false
  user_data_replace_on_change = true
  user_data                   = <<-EOF
    #!/bin/bash
    dnf install -y docker
    systemctl enable --now docker
    docker run -d --restart unless-stopped -p 8080:8080 \
      -e SPRING_DATASOURCE_URL="jdbc:mysql://${module.mysql.address}:3306/mandatory_db?allowPublicKeyRetrieval=true&allowMultiQueries=false&noAccessToProcedureBodies=true&allowLoadLocalInfileInPath=/flyway/fixtures/v10" \
      -e SPRING_DATASOURCE_USERNAME=mandatory \
      -e SPRING_DATASOURCE_PASSWORD="${var.db_password}" \
      -e SPRING_FLYWAY_ENABLED=true \
      -e SPRING_FLYWAY_USER=mandatory \
      -e SPRING_FLYWAY_PASSWORD="${var.db_password}" \
      -e APP_DB_PASSWORD="${var.app_db_password}" \
      -e BACKUP_DB_PASSWORD="${var.backup_db_password}" \
      -e ADMIN_DB_PASSWORD="${var.admin_db_password}" \
      -e READONLY_DB_PASSWORD="${var.readonly_db_password}" \
      -e RESTRICTED_DB_PASSWORD="${var.restricted_db_password}" \
      -e SPRING_PROFILES_ACTIVE=demo-auth,mysql \
      -e OPENROUTER_API_KEY="${var.openrouter_api_key}" \
      emilnorsker/mandatory-backend:${var.image_tag}
    docker run -d --restart unless-stopped -p 8081:8080 emilnorsker/mandatory-swagger:${var.image_tag}
    EOF

  tags = {
    Name = "mandatory-db"
  }
}

module "vpc_address" {
  source      = "./vpc/address"
  instance_id = aws_instance.app.id
}

output "address" {
  value = module.vpc_address.public_ip
}

module "mysql" {
  source                 = "./mysql"
  password               = var.db_password
  vpc_security_group_ids = [module.access.security_group_id]
}

module "mongo" {
  source = "./mongo"
}

resource "aws_docdb_subnet_group" "mongo" {
  name       = "mandatory-db"
  subnet_ids = module.vpc.subnet_ids
}

resource "aws_docdb_cluster" "mongo" {
  cluster_identifier              = "mandatory-db-mongo"
  engine                          = "docdb"
  engine_version                  = "8.0.3"
  master_username                 = "mandatory"
  master_password                 = var.db_password
  db_subnet_group_name            = aws_docdb_subnet_group.mongo.name
  vpc_security_group_ids          = [module.access.security_group_id]
  enabled_cloudwatch_logs_exports = ["audit", "profiler"]
  skip_final_snapshot             = true
}

resource "aws_docdb_cluster_instance" "mongo" {
  identifier         = "mandatory-db-mongo"
  cluster_identifier = aws_docdb_cluster.mongo.id
  instance_class     = "db.t4g.medium"
}

data "neo4jaura_projects" "this" {}

resource "neo4jaura_instance" "neo4j" {
  name           = "mandatory-db"
  cloud_provider = "aws"
  region         = "eu-central-1"
  memory         = "1GB"
  storage        = "2GB"
  type           = "professional-db"
  version        = "5"
  project_id     = data.neo4jaura_projects.this.projects[0].id
}

moved {
  from = aws_db_instance.mysql
  to   = module.mysql.aws_db_instance.this
}
