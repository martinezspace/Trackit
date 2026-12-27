# TrackIt online: one server behind CloudFront, with its own login. docs/architecture/aws.md explains the choices.

terraform {
  required_version = ">= 1.10"
  backend "s3" {
    bucket       = "trackit-state-6db2b726"
    key          = "live.tfstate"
    region       = "eu-north-1"
    use_lockfile = true
  }
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
    random = {
      source  = "hashicorp/random"
      version = "~> 3.0"
    }
  }
}

provider "aws" {
  # The only region this AWS project may use
  region = "eu-north-1"

  default_tags {
    tags = { project = "trackit", managed-by = "terraform" }
  }
}

data "aws_caller_identity" "me" {}

resource "random_id" "suffix" {
  byte_length = 4
}

locals {
  name    = "trackit-live"
  address = "https://${aws_cloudfront_distribution.web.domain_name}"
  images  = "${data.aws_caller_identity.me.account_id}.dkr.ecr.eu-north-1.amazonaws.com/${local.name}"
  # Secrets are made by scripts/live-secrets.sh and never pass through Terraform, whose state would keep them readable
  parameters = "/trackit/live"
}

module "login" {
  source = "../modules/login"
  name   = local.name
  web    = local.address
}

output "address" {
  value = local.address
}

output "login_issuer" {
  value = module.login.issuer
}

output "login_client_id" {
  value = module.login.client_id
}

output "login_page" {
  value = module.login.page
}
