# Emails when this month's cost passes $10, $30 and $60. Credits aren't subtracted, or it would stay silent until they
# run out and then surprise you.
resource "aws_budgets_budget" "monthly" {
  name         = "trackit-monthly"
  budget_type  = "COST"
  limit_amount = "60"
  limit_unit   = "USD"
  time_unit    = "MONTHLY"

  cost_types {
    include_credit = false
    include_refund = false
  }

  dynamic "notification" {
    for_each = [10, 30, 60]
    content {
      comparison_operator        = "GREATER_THAN"
      threshold                  = notification.value
      threshold_type             = "ABSOLUTE_VALUE"
      notification_type          = "ACTUAL"
      subscriber_email_addresses = [var.alert_email]
    }
  }
}
