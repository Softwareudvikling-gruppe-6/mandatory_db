resource "aws_neptune_cluster" "movies" { # NOSONAR existing unencrypted cluster; encryption would replace it
  cluster_identifier                  = "movies"
  engine                              = "neptune"
  engine_version                      = "1.4.5.1"
  iam_database_authentication_enabled = true
  apply_immediately                   = true
  skip_final_snapshot                 = true
  deletion_protection                 = false
}

resource "aws_neptune_cluster_instance" "movies" {
  cluster_identifier = aws_neptune_cluster.movies.id
  instance_class     = "db.t4g.medium"
  engine             = "neptune"
}
