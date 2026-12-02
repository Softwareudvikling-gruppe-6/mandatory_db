variable "instance_id" {
  type = string
}

resource "aws_eip" "app" {
  domain = "vpc"
}

resource "aws_eip_association" "app" {
  instance_id   = var.instance_id
  allocation_id = aws_eip.app.id
}

output "public_ip" {
  value = aws_eip.app.public_ip
}
