resource "aws_neptune_cluster" "movies" {
  cluster_identifier                  = "movies"
  engine                              = "neptune"
  engine_version                      = "1.4.5"
  backup_retention_period             = 7
  iam_database_authentication_enabled = true
  apply_immediately                   = true
  skip_final_snapshot                 = false
  deletion_protection                 = true
}

resource "aws_neptune_cluster_instance" "movies" {
  cluster_identifier = aws_neptune_cluster.movies.id
  instance_class     = "db.t4g.medium"
  engine             = "neptune"
}
