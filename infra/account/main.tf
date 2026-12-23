# What the AWS project needs once, whatever runs in it: alerts about cost, and the login used on your own machine.
# Nothing here costs money at this size.

terraform {
  required_version = ">= 1.10"
  backend "s3" {
    bucket       = "trackit-state-6db2b726"
    key          = "account.tfstate"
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

variable "alert_email" {
  description = "Who hears about cost. Kept in terraform.tfvars, which isn't in git."
  type        = string
}
