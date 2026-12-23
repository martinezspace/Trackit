locals {
  buckets = {
    web     = "${local.name}-web-${random_id.suffix.hex}"
    uploads = "${local.name}-uploads-${random_id.suffix.hex}"
    backups = "${local.name}-backups-${random_id.suffix.hex}"
    deploy  = "${local.name}-deploy-${random_id.suffix.hex}"
  }
}

resource "aws_s3_bucket" "this" {
  for_each = local.buckets
  bucket   = each.value
}

resource "aws_s3_bucket_public_access_block" "this" {
  for_each                = aws_s3_bucket.this
  bucket                  = each.value.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

# Broker files are needed only while they're imported
resource "aws_s3_bucket_lifecycle_configuration" "uploads" {
  bucket = aws_s3_bucket.this["uploads"].id
  rule {
    id     = "delete-after-30-days"
    status = "Enabled"
    filter {}
    expiration {
      days = 30
    }
  }
}

# The server may add backups but not delete them, and an overwritten one stays as an older version
resource "aws_s3_bucket_versioning" "backups" {
  bucket = aws_s3_bucket.this["backups"].id
  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "backups" {
  bucket = aws_s3_bucket.this["backups"].id
  rule {
    id     = "keep-30-days"
    status = "Enabled"
    filter {}
    expiration {
      days = 30
    }
    noncurrent_version_expiration {
      noncurrent_days = 7
    }
  }
}

resource "aws_ecr_repository" "service" {
  for_each             = toset(["investment-service", "bank-account-service", "social-service", "price-worker"])
  name                 = "${local.name}/${each.value}"
  image_tag_mutability = "IMMUTABLE"
  force_delete         = true

  image_scanning_configuration {
    scan_on_push = true
  }
}

# Storage costs by size, and going back needs only the last few
resource "aws_ecr_lifecycle_policy" "service" {
  for_each   = aws_ecr_repository.service
  repository = each.value.name
  policy = jsonencode({
    rules = [{
      rulePriority = 1
      selection    = { tagStatus = "any", countType = "imageCountMoreThan", countNumber = 4 }
      action       = { type = "expire" }
    }]
  })
}

output "buckets" {
  value = local.buckets
}

output "images" {
  value = "${data.aws_caller_identity.me.account_id}.dkr.ecr.eu-north-1.amazonaws.com/${local.name}"
}
