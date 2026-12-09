variable "db_password" {
  type      = string
  sensitive = true
}

variable "app_db_password" {
  type      = string
  sensitive = true
}

variable "app_admin_db_password" {
  type      = string
  sensitive = true
}

variable "jwt_secret" {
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