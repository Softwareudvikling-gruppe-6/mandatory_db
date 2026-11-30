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

module "vpc" {
  source = "./vpc"
}

module "access" {
  source = "./access"
  vpc_id = module.vpc.id
}

resource "aws_ecs_cluster" "this" {
  name = "mandatory-db"
}

resource "aws_ecs_task_definition" "backend" {
  family                   = "backend"
  network_mode             = "awsvpc"
  requires_compatibilities = ["FARGATE"]
  cpu                      = "256"
  memory                   = "512"
  execution_role_arn       = module.access.execution_role_arn

  container_definitions = jsonencode([{
    name         = "backend"
    image        = "emilnorsker/mandatory-backend:latest"
    essential    = true
    portMappings = [{ containerPort = 8080 }]
    environment = [
      { name = "SPRING_DATASOURCE_URL", value = "jdbc:mysql://${module.mysql.address}:3306/mandatory_db" },
      { name = "SPRING_DATASOURCE_USERNAME", value = "mandatory" },
      { name = "SPRING_DATASOURCE_PASSWORD", value = var.db_password },
      { name = "SPRING_FLYWAY_USER", value = "mandatory" },
      { name = "SPRING_FLYWAY_PASSWORD", value = var.db_password },
      { name = "SPRING_PROFILES_ACTIVE", value = "demo-auth" }
    ]
  }])
}

resource "aws_ecs_task_definition" "swagger" {
  family                   = "swagger"
  network_mode             = "awsvpc"
  requires_compatibilities = ["FARGATE"]
  cpu                      = "256"
  memory                   = "512"
  execution_role_arn       = module.access.execution_role_arn

  container_definitions = jsonencode([{
    name         = "swagger"
    image        = "emilnorsker/mandatory-swagger:latest"
    essential    = true
    portMappings = [{ containerPort = 8080 }]
  }])
}

resource "aws_ecs_service" "backend" {
  name            = "backend"
  cluster         = aws_ecs_cluster.this.id
  task_definition = aws_ecs_task_definition.backend.arn
  desired_count   = 1
  launch_type     = "FARGATE"

  network_configuration {
    subnets          = module.vpc.subnet_ids
    security_groups  = [module.access.security_group_id]
    assign_public_ip = true
  }
}

resource "aws_ecs_service" "swagger" {
  name            = "swagger"
  cluster         = aws_ecs_cluster.this.id
  task_definition = aws_ecs_task_definition.swagger.arn
  desired_count   = 1
  launch_type     = "FARGATE"

  network_configuration {
    subnets          = module.vpc.subnet_ids
    security_groups  = [module.access.security_group_id]
    assign_public_ip = true
  }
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
