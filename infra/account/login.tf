# Who can log in while TrackIt runs on your own machine. The live app has its own pool, so a mistake here can't reach it.
module "login" {
  source = "../modules/login"
  name   = "trackit-dev"
  web    = "http://localhost:5173"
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

moved {
  from = aws_cognito_user_pool.dev
  to   = module.login.aws_cognito_user_pool.this
}

moved {
  from = aws_cognito_user_pool_client.web
  to   = module.login.aws_cognito_user_pool_client.web
}

moved {
  from = aws_cognito_user_pool_domain.dev
  to   = module.login.aws_cognito_user_pool_domain.this
}

moved {
  from = aws_cognito_managed_login_branding.web
  to   = module.login.aws_cognito_managed_login_branding.web
}

moved {
  from = random_id.login_domain
  to   = module.login.random_id.login_domain
}
