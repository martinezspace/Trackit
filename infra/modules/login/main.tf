# A login by invitation only, with the web app as its client. Used once for your own machine and once for the live app.

terraform {
  required_providers {
    aws    = { source = "hashicorp/aws" }
    random = { source = "hashicorp/random" }
  }
}

variable "name" {
  description = "Of the pool, and the start of its login page's address"
  type        = string
}

variable "web" {
  description = "Where the web app is, such as https://example.com, without a slash at the end"
  type        = string
}

resource "aws_cognito_user_pool" "this" {
  name                = var.name
  user_pool_tier      = "ESSENTIALS"
  deletion_protection = "ACTIVE"

  # Can't be changed after the pool is made
  username_attributes = ["email"]
  username_configuration {
    case_sensitive = false
  }

  # Invite-only: nobody can sign up, people are added
  admin_create_user_config {
    allow_admin_create_user_only = true
    invite_message_template {
      email_subject = "Your TrackIt login"
      email_message = "You can log in to TrackIt with {username} and this temporary password: {####}<br>You choose your own password the first time."
      sms_message   = "TrackIt: {username}, {####}"
    }
  }

  auto_verified_attributes = ["email"]
  user_attribute_update_settings {
    attributes_require_verification_before_update = ["email"]
  }
  account_recovery_setting {
    recovery_mechanism {
      name     = "verified_email"
      priority = 1
    }
  }

  password_policy {
    minimum_length                   = 12
    require_lowercase                = true
    require_uppercase                = true
    require_numbers                  = true
    require_symbols                  = false
    temporary_password_validity_days = 7
  }

  # An authenticator app, for those who turn it on
  mfa_configuration = "OPTIONAL"
  software_token_mfa_configuration {
    enabled = true
  }
}

resource "aws_cognito_user_pool_client" "web" {
  name         = "trackit-web"
  user_pool_id = aws_cognito_user_pool.this.id

  # A web app can't keep a secret. PKCE protects the login instead.
  generate_secret                      = false
  allowed_oauth_flows_user_pool_client = true
  allowed_oauth_flows                  = ["code"]
  allowed_oauth_scopes                 = ["openid", "email"]
  supported_identity_providers         = ["COGNITO"]
  callback_urls                        = ["${var.web}/login/finished"]
  logout_urls                          = ["${var.web}/"]

  # The same answer whether or not an address has an account
  prevent_user_existence_errors = "ENABLED"
  enable_token_revocation       = true

  # The access token is renewed without asking for a day, each time with a new refresh token
  access_token_validity  = 15
  id_token_validity      = 15
  refresh_token_validity = 1
  token_validity_units {
    access_token  = "minutes"
    id_token      = "minutes"
    refresh_token = "days"
  }
  explicit_auth_flows = ["ALLOW_USER_SRP_AUTH"]
  refresh_token_rotation {
    feature                    = "ENABLED"
    retry_grace_period_seconds = 30
  }
}

# The address of the login page has to be free in the whole region
resource "random_id" "login_domain" {
  byte_length = 4
}

resource "aws_cognito_user_pool_domain" "this" {
  domain                = "${var.name}-${random_id.login_domain.hex}"
  user_pool_id          = aws_cognito_user_pool.this.id
  managed_login_version = 2
}

resource "aws_cognito_managed_login_branding" "web" {
  user_pool_id                = aws_cognito_user_pool.this.id
  client_id                   = aws_cognito_user_pool_client.web.id
  use_cognito_provided_values = true
}

output "issuer" {
  value = "https://${aws_cognito_user_pool.this.endpoint}"
}

output "arn" {
  value = aws_cognito_user_pool.this.arn
}

output "client_id" {
  value = aws_cognito_user_pool_client.web.id
}

output "page" {
  value = "https://${aws_cognito_user_pool_domain.this.domain}.auth.${aws_cognito_user_pool.this.region}.amazoncognito.com"
}
