# Lets GitHub put a version online (.github/workflows/release.yml). It gets access for an hour at a time and only for
# a version tag of this repository, so no AWS keys are stored there. Whoever can push such a tag can release.

resource "aws_iam_openid_connect_provider" "github" {
  url            = "https://token.actions.githubusercontent.com"
  client_id_list = ["sts.amazonaws.com"]
}

data "aws_iam_policy_document" "github" {
  statement {
    actions = ["sts:AssumeRoleWithWebIdentity"]
    principals {
      type        = "Federated"
      identifiers = [aws_iam_openid_connect_provider.github.arn]
    }
    condition {
      test     = "StringEquals"
      variable = "token.actions.githubusercontent.com:aud"
      values   = ["sts.amazonaws.com"]
    }
    condition {
      test     = "StringLike"
      variable = "token.actions.githubusercontent.com:sub"
      values = [
        "repo:martinezspace/Trackit:ref:refs/tags/v*",
        # How GitHub writes it for newer repositories, and for this one if it's ever renamed
        "repo:martinezspace@64554854/Trackit@1176217314:ref:refs/tags/v*",
      ]
    }
  }
}

resource "aws_iam_role" "release" {
  name                 = "${local.name}-release"
  assume_role_policy   = data.aws_iam_policy_document.github.json
  max_session_duration = 3600
}

data "aws_iam_policy_document" "release" {
  statement {
    sid       = "ReadSettings"
    actions   = ["ssm:GetParameter"]
    resources = [aws_ssm_parameter.release.arn]
  }
  statement {
    sid       = "LogInToImages"
    actions   = ["ecr:GetAuthorizationToken"]
    resources = ["*"]
  }
  statement {
    sid = "SendImages"
    actions = [
      "ecr:BatchCheckLayerAvailability", "ecr:BatchGetImage", "ecr:CompleteLayerUpload", "ecr:DescribeImages",
      "ecr:GetDownloadUrlForLayer", "ecr:InitiateLayerUpload", "ecr:PutImage", "ecr:UploadLayerPart",
    ]
    resources = [for repository in aws_ecr_repository.service : repository.arn]
  }
  statement {
    sid       = "SendFiles"
    actions   = ["s3:PutObject"]
    resources = ["${aws_s3_bucket.this["deploy"].arn}/*", "${aws_s3_bucket.this["web"].arn}/*"]
  }
  statement {
    sid       = "ShowTheNewPage"
    actions   = ["cloudfront:CreateInvalidation"]
    resources = [aws_cloudfront_distribution.web.arn]
  }
  statement {
    sid     = "StartOnTheServer"
    actions = ["ssm:SendCommand"]
    resources = [
      aws_instance.server.arn,
      "arn:aws:ssm:eu-north-1::document/AWS-RunShellScript",
    ]
  }
  statement {
    sid       = "SeeHowItWent"
    actions   = ["ssm:GetCommandInvocation"]
    resources = ["*"]
  }
}

resource "aws_iam_role_policy" "release" {
  name   = "release"
  role   = aws_iam_role.release.id
  policy = data.aws_iam_policy_document.release.json
}

# What scripts/deploy.sh needs to know, so that it doesn't have to read Terraform's state. Nothing here is secret.
# It isn't under /trackit/live, which the server copies into its settings.
resource "aws_ssm_parameter" "release" {
  name = "/trackit/release/live"
  type = "String"
  value = jsonencode({
    address         = local.address
    images          = local.images
    server          = aws_instance.server.id
    distribution    = aws_cloudfront_distribution.web.id
    login_issuer    = module.login.issuer
    login_client_id = module.login.client_id
    buckets         = { for name, bucket in aws_s3_bucket.this : name => bucket.bucket }
  })
}
