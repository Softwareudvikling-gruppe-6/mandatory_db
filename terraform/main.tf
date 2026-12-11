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

locals {
  docdb_mongodb_uri = "mongodb://mandatory:${urlencode(var.db_password)}@${aws_docdb_cluster.mongo.endpoint}:27017/mandatory_db?tls=true&retryWrites=false"
}

resource "aws_iam_role" "app_ssm" {
  name = "mandatory-db-app-ssm"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Action = "sts:AssumeRole"
      Effect = "Allow"
      Principal = {
        Service = "ec2.amazonaws.com"
      }
    }]
  })
}

resource "aws_iam_role_policy_attachment" "app_ssm" {
  role       = aws_iam_role.app_ssm.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

resource "aws_iam_instance_profile" "app_ssm" {
  name = "mandatory-db-app-ssm"
  role = aws_iam_role.app_ssm.name
}

resource "aws_instance" "app" {
  ami                         = data.aws_ami.al2023.id
  instance_type               = "t3.small"
  subnet_id                   = sort(module.vpc.subnet_ids)[0]
  vpc_security_group_ids      = [module.access.security_group_id]
  iam_instance_profile        = aws_iam_instance_profile.app_ssm.name
  associate_public_ip_address = false
  user_data_replace_on_change = true
  user_data                   = <<-EOF
    #!/bin/bash
    dnf install -y docker
    systemctl enable --now docker
    docker network create mandatory
    docker run -d --restart unless-stopped --name mandatory-backend-mysql --network mandatory \
      -e SPRING_DATASOURCE_URL="jdbc:mysql://${module.mysql.address}:3306/mandatory_db?allowPublicKeyRetrieval=true&allowMultiQueries=false&noAccessToProcedureBodies=true&allowLoadLocalInfileInPath=/flyway/fixtures/v10" \
      -e SPRING_FLYWAY_USER=mandatory \
      -e SPRING_FLYWAY_PASSWORD="${var.db_password}" \
      -e APP_DB_PASSWORD="${var.app_db_password}" \
      -e APP_ADMIN_DB_PASSWORD="${var.app_admin_db_password}" \
      -e JWT_SECRET="${var.jwt_secret}" \
      -e BACKUP_DB_PASSWORD="${var.backup_db_password}" \
      -e ADMIN_DB_PASSWORD="${var.admin_db_password}" \
      -e READONLY_DB_PASSWORD="${var.readonly_db_password}" \
      -e RESTRICTED_DB_PASSWORD="${var.restricted_db_password}" \
      -e SPRING_PROFILES_ACTIVE=demo-auth,mysql \
      -e OPENROUTER_API_KEY="${var.openrouter_api_key}" \
      emilnorsker/mandatory-backend:${var.image_tag}
    docker run -d --restart unless-stopped --name mandatory-backend-mongodb --network mandatory \
      -e SPRING_PROFILES_ACTIVE=demo-auth,mongodb \
      -e MONGODB_URI="${local.docdb_mongodb_uri}" \
      -e JWT_SECRET="${var.jwt_secret}" \
      emilnorsker/mandatory-backend:${var.image_tag}
    docker run -d --restart unless-stopped --name mandatory-backend-neo4j --network mandatory \
      -e SPRING_PROFILES_ACTIVE=demo-auth,neo4j \
      -e JWT_SECRET="${var.jwt_secret}" \
      -e NEO4J_URI="${neo4jaura_instance.neo4j.connection_url}" \
      -e NEO4J_USER="${neo4jaura_instance.neo4j.username}" \
      -e NEO4J_PASSWORD="${neo4jaura_instance.neo4j.password}" \
      emilnorsker/mandatory-backend:${var.image_tag}
    cat > /opt/mandatory-api.conf <<'NGINX'
    worker_processes 1;
    error_log /var/log/nginx/error.log warn;
    pid /var/run/nginx.pid;
    events { worker_connections 128; }
    http {
      server {
        listen 80;
        location /mysql/ { proxy_pass http://mandatory-backend-mysql:8080/; proxy_set_header Host $http_host; proxy_set_header X-Forwarded-Prefix /mysql; proxy_cookie_path /mysql /mysql; proxy_cookie_path / /mysql; }
        location /mongodb/ { proxy_pass http://mandatory-backend-mongodb:8080/; proxy_set_header Host $http_host; proxy_set_header X-Forwarded-Prefix /mongodb; proxy_cookie_path /mongodb /mongodb; proxy_cookie_path / /mongodb; }
        location /neo4j/ { proxy_pass http://mandatory-backend-neo4j:8080/; proxy_set_header Host $http_host; proxy_set_header X-Forwarded-Prefix /neo4j; proxy_cookie_path /neo4j /neo4j; proxy_cookie_path / /neo4j; }
      }
    }
    NGINX
    docker run -d --restart unless-stopped --name mandatory-api --network mandatory -p 8080:80 \
      -v /opt/mandatory-api.conf:/etc/nginx/nginx.conf:ro nginx:1.30.8-alpine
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

output "api_mysql_url" {
  value = "http://${module.vpc_address.public_ip}:8080/mysql"
}

output "api_mongodb_url" {
  value = "http://${module.vpc_address.public_ip}:8080/mongodb"
}

output "api_neo4j_url" {
  value = "http://${module.vpc_address.public_ip}:8080/neo4j"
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
  status         = "running"
}

moved {
  from = aws_db_instance.mysql
  to   = module.mysql.aws_db_instance.this
}
