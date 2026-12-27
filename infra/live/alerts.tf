# Emails when something is wrong. The server checks itself every 5 minutes (server/check.sh) and reports 1 or 0 for each
# of these. Free: AWS doesn't charge for the first 10 metrics, 10 alarms and 1,000 emails.
# Apply after a release that has check.sh, or the first one says that the site doesn't report.

variable "alert_email" {
  description = "Who hears when something is wrong. Kept in terraform.tfvars, which isn't in git."
  type        = string
}

resource "aws_sns_topic" "alerts" {
  name = "${local.name}-alerts"
}

# AWS first sends an email with a link to confirm
resource "aws_sns_topic_subscription" "email" {
  topic_arn = aws_sns_topic.alerts.arn
  protocol  = "email"
  endpoint  = var.alert_email
}

locals {
  alerts = {
    Site   = { name = "TrackIt is down", about = "The site or one of its services didn't answer for 15 minutes, or the server stopped reporting. See the newest release on GitHub, then the server's logs." }
    Backup = { name = "TrackIt backup is missing", about = "No backup was saved for 26 hours. On the server: journalctl -u trackit-backup" }
    Prices = { name = "TrackIt prices are old", about = "Prices weren't updated for 26 hours. On the server: journalctl -u trackit-prices" }
    Banks  = { name = "TrackIt bank updates fail", about = "A connected bank wasn't updated for 26 hours. The reason is on its connection in Banking." }
    Disk   = { name = "TrackIt disk is nearly full", about = "One of the server's disks is over 85% full." }
  }
}

resource "aws_cloudwatch_metric_alarm" "this" {
  for_each            = local.alerts
  alarm_name          = each.value.name
  alarm_description   = each.value.about
  namespace           = "TrackIt"
  metric_name         = each.key
  statistic           = "Minimum"
  comparison_operator = "LessThanThreshold"
  threshold           = 1
  period              = 300
  # Three in a row, so that a release doesn't count
  evaluation_periods = 3
  # A server that's gone reports nothing. One email about that is enough.
  treat_missing_data = each.key == "Site" ? "breaching" : "ignore"
  alarm_actions      = [aws_sns_topic.alerts.arn]
  ok_actions         = [aws_sns_topic.alerts.arn]
}
