# A small network with only the server in it

resource "aws_vpc" "this" {
  cidr_block           = "10.20.0.0/16"
  enable_dns_hostnames = true
  tags                 = { Name = local.name }
}

resource "aws_internet_gateway" "this" {
  vpc_id = aws_vpc.this.id
}

resource "aws_subnet" "this" {
  vpc_id            = aws_vpc.this.id
  cidr_block        = "10.20.1.0/24"
  availability_zone = "eu-north-1a"
  tags              = { Name = local.name }
}

resource "aws_route_table" "this" {
  vpc_id = aws_vpc.this.id
  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.this.id
  }
}

resource "aws_route_table_association" "this" {
  subnet_id      = aws_subnet.this.id
  route_table_id = aws_route_table.this.id
}

# The server has a public address to reach out with, because a NAT gateway would cost more than the server. Nothing can
# come in through it: the only rule that lets anything in names CloudFront's private connection (cdn.tf).
resource "aws_security_group" "server" {
  name        = "${local.name}-server"
  description = "Only CloudFront comes in"
  vpc_id      = aws_vpc.this.id
}

resource "aws_vpc_security_group_egress_rule" "all" {
  security_group_id = aws_security_group.server.id
  ip_protocol       = "-1"
  cidr_ipv4         = "0.0.0.0/0"
}

data "aws_ssm_parameter" "image" {
  name = "/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-default-arm64"
}

# 2 GB of memory is the most that AWS's free plan allows here. server/compose.yml shares it out.
resource "aws_instance" "server" {
  ami                         = data.aws_ssm_parameter.image.insecure_value
  instance_type               = "t4g.small"
  subnet_id                   = aws_subnet.this.id
  vpc_security_group_ids      = [aws_security_group.server.id]
  associate_public_ip_address = true
  iam_instance_profile        = aws_iam_instance_profile.server.name
  user_data                   = file("${path.module}/server/setup.sh")
  tags                        = { Name = local.name }

  # Lets the services start at full speed. It costs extra only when the server is busy for most of a day, which the
  # alerts about cost would tell.
  credit_specification {
    cpu_credits = "unlimited"
  }

  metadata_options {
    http_tokens = "required"
    # investment-service (uploads) and social-service (logins) read their access from inside a container
    http_put_response_hop_limit = 2
  }

  root_block_device {
    volume_type = "gp3"
    volume_size = 8
    encrypted   = true
  }

  lifecycle {
    # A newer system image or setup would replace the server. That's done on purpose, not by accident.
    ignore_changes = [ami, user_data]
  }
}

# The database is on a disk of its own, so that replacing the server keeps it
resource "aws_ebs_volume" "data" {
  availability_zone = aws_subnet.this.availability_zone
  type              = "gp3"
  size              = 4
  encrypted         = true
  tags              = { Name = "${local.name}-data" }

  lifecycle {
    prevent_destroy = true
  }
}

resource "aws_volume_attachment" "data" {
  device_name                    = "/dev/sdf"
  volume_id                      = aws_ebs_volume.data.id
  instance_id                    = aws_instance.server.id
  stop_instance_before_detaching = true
}

# What the server itself may do in AWS

data "aws_iam_policy_document" "ec2" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["ec2.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "server" {
  name               = "${local.name}-server"
  assume_role_policy = data.aws_iam_policy_document.ec2.json
}

resource "aws_iam_instance_profile" "server" {
  name = "${local.name}-server"
  role = aws_iam_role.server.name
}

# Access goes through Session Manager, so there's no SSH
resource "aws_iam_role_policy_attachment" "session_manager" {
  role       = aws_iam_role.server.name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

data "aws_iam_policy_document" "server" {
  statement {
    actions   = ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"]
    resources = ["${aws_s3_bucket.this["uploads"].arn}/*"]
  }
  statement {
    actions   = ["s3:PutObject", "s3:GetObject"]
    resources = ["${aws_s3_bucket.this["backups"].arn}/*"]
  }
  statement {
    actions   = ["s3:GetObject"]
    resources = ["${aws_s3_bucket.this["deploy"].arn}/*"]
  }
  statement {
    actions   = ["ssm:GetParametersByPath"]
    resources = ["arn:aws:ssm:eu-north-1:${data.aws_caller_identity.me.account_id}:parameter${local.parameters}"]
  }
  statement {
    actions   = ["ecr:GetAuthorizationToken"]
    resources = ["*"]
  }
  statement {
    actions   = ["ecr:BatchGetImage", "ecr:GetDownloadUrlForLayer"]
    resources = [for repository in aws_ecr_repository.service : repository.arn]
  }
  statement {
    # Someone who deletes their account loses their login too
    actions   = ["cognito-idp:AdminDeleteUser"]
    resources = [module.login.arn]
  }
  statement {
    # What server/check.sh reports
    actions   = ["cloudwatch:PutMetricData"]
    resources = ["*"]
    condition {
      test     = "StringEquals"
      variable = "cloudwatch:namespace"
      values   = ["TrackIt"]
    }
  }
}

resource "aws_iam_role_policy" "server" {
  name   = "trackit"
  role   = aws_iam_role.server.id
  policy = data.aws_iam_policy_document.server.json
}

output "server_id" {
  value = aws_instance.server.id
}
