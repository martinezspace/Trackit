# AWS setup

How TrackIt runs online and how code gets there, all described in Terraform under `infra/`. Region: Stockholm (`eu-north-1`).

## The AWS account

Made on 22 December 2026 as AWS's new kind of account, a **project**. It differs from what most guides describe:

- You sign in as the project's owner, with two-step login. There's no root user to protect and no separate user to create.
- AWS chose the region from the country, and only Stockholm can be used. Frankfurt would need AWS's "advanced features", which make you run the whole organization yourself.
- Everything below is available in it. Settings are at https://settings.aws.com.
- It's on the free plan, with $100 in credits until 22 June 2027. **When the credits or the time run out, AWS closes the account** and deletes everything 90 days later, unless it's moved to the paid plan first. Unused credits move along.

**From your own machine:** `aws login` opens the browser and gives access for up to 12 hours, `aws logout` ends it. No access keys. Then, in `infra/account`:

```bash
terraform init      # once
terraform plan      # what would change
terraform apply
```

`infra/account` holds what's needed once: emails when a month costs more than $10, $30 and $60 (counted without credits), and the login pool for your own machine. `terraform.tfvars` has the address for those emails (`alert_email = "..."`). It's only on your machine. What Terraform remembers (its state) is in S3, with every earlier version.

## What runs where

Built on 22 December 2026 in `infra/live`. Always the cheapest that works, at Marcin's request.

```mermaid
flowchart LR
    you([Browser]) --> cf[CloudFront]
    you -.->|log in| cog[Cognito]
    cf --> s3[(S3<br/>web app)]
    cf -->|"/api", private connection| proxy
    subgraph ec2 [One server, 2 GB, Docker Compose]
        proxy[Caddy] --> inv[investment] & bank[bank-account] & soc[social]
        inv & bank & soc --> pg[(Postgres<br/>own disk)]
        pw[price-worker<br/>once a day] --> inv
    end
    inv --> up[(S3<br/>uploads, 30 days)]
    pg -->|every night| bk[(S3<br/>backups, 30 days)]
```

- The web app and API share one address, CloudFront's free one, so no cross-origin setup is needed. A domain can come later.
- **Nothing can reach the server except CloudFront**, over a private connection (a VPC origin). The server has a public address only to reach out, because a NAT gateway would cost more than the server, and NBP and EODHD can't be reached without one.
- There is no SSH. Commands go through AWS Session Manager.
- Caddy (`server/Caddyfile`) sends `/api/investments`, `/api/banking` and `/api/social` to their services and takes away `X-Internal-Key` and `X-User-Id` from outside. The gateway replaces it later.
- The database is on its own encrypted disk, which stays when the server is replaced.
- Secrets are in Parameter Store (`/trackit/live/`), made by `scripts/live-secrets.sh`. They aren't in Terraform's state.
- **The live app has its own login pool and its own data**, apart from what's on your computer.

**Not there yet:** `analytics-service` (the web app doesn't use it), events, and alerts when something is down.

**The trade-off:** one server means a minute or two without the app while a new version starts, and an outage if it fails. At worst a day of changes is lost, since the last nightly backup.

## Cost

Per month, always on, without tax, with AWS's prices for Stockholm on 22 December 2026:

| Item | Cost |
|---|---|
| Server (t4g.small, 2 GB) | $12.60 |
| Public address | $3.65 |
| Disks (8 GB for the server, 4 GB for the database) | $1.00 |
| Images, backups, files, CloudFront, Cognito, secrets | cents |
| **Total** | **about $17.50** |

AWS showed $140 in credits left on 22 December 2026, enough for about 8 months. The free plan ends before that, on 22 June 2027, and AWS closes the account then unless it was moved to the paid plan first.

The free plan allows at most 2 GB of memory in this family, and no spot servers. **On the paid plan a spot server would cost about $3.50 instead of $12.60**, and AWS may stop it for a while at any time. Other ways to save: stop the server at night (about $3), or commit to a year once the size is settled (around a third of the server).

A separate RDS database would add about $14. With four services and more people, a 4 GB server would cost twice as much as this one.

New accounts get $100 in credits, plus up to $100 more, valid for 12 months. The free plan ends after 6 months or when the credits run out, and it isn't meant for sensitive data. Use the paid plan before storing anyone else's data. Credits still apply there.

On the free plan nothing is charged at all. Budget alerts are set up.

## Connecting banks

The live app uses its own application at Enable Banking, registered for production with the redirect URL `https://deqjlhd346p2c.cloudfront.net/banking/connected`. Your computer keeps the sandbox one. In restricted mode only accounts linked to the application at Enable Banking can be read, and it leaves out all others.

`scripts/live-secrets.sh` takes it from `.env`: `LIVE_ENABLE_BANKING_APP_ID` and `LIVE_ENABLE_BANKING_KEY_PATH`. The key goes to Parameter Store and then into a file on the server that only the services can read. Without these two, everything else works and connecting answers 503.

## Putting a version online

A version goes online when its tag is pushed:

```bash
git push                       # and wait until its checks are green
git tag v0.1.0
git push origin v0.1.0
```

GitHub (`.github/workflows/release.yml`) runs every check again and then `scripts/deploy.sh`. The app is away for a minute or two.

```mermaid
flowchart LR
    tag[Version tag, e.g. v0.3.0] --> ci[Build and test]
    ci --> img[Build images]
    img --> prod[Start on the server]
    prod --> chk{Every service<br/>answers?}
    chk -->|yes| web[Replace the web app]
    chk -->|no| back[Back to the last version]
```

- **Going back:** "Re-run all jobs" on the earlier version's run in GitHub.
- GitHub gets AWS access for an hour at a time through OIDC (`infra/live/release.tf`), only for a `v*` tag of this repository. No AWS keys are stored there. Whoever can push such a tag can release.
- The repository and its logs are public. The AWS account's number is the GitHub secret `AWS_ACCOUNT_ID` only so that it's left out of them.
- Versions follow semantic versioning. 1.0.0 is the end of milestone 5.
- Database migrations must work with both the old and the new version, because going back doesn't undo them.
- Changes in `infra/` aren't part of a release: run `terraform apply` by hand.
- A temporary staging before production comes later.

By hand, after `aws login`:

```bash
scripts/deploy.sh [commit]     # the same release from your computer, when GitHub can't
scripts/live-secrets.sh        # after changing EODHD_API_KEY or LIVE_ENABLE_BANKING_* in .env, then release
scripts/restore-check.sh       # tries the newest backup on your computer
scripts/update-prices.sh       # newest prices now, instead of at half past midnight
```

## Staging

The same Terraform with smaller settings, made-up data and its own address. It's created for a release test and removed afterwards, with a nightly check that removes one that was forgotten. Never copy production data into it.

## Backups and monitoring

| What | How |
|---|---|
| Database | Every night to S3, kept for 30 days. The server can add backups but not delete them. |
| Restore test | Once in milestone 3, then every few months |
| Server | No backup. Terraform and the deployment rebuild it. |
| Alerts | An email when the site is down for 15 minutes, a backup, the prices or a bank is 26 hours late, or a disk is over 85% full, and another when it works again. Cost has its own emails. |
| Logs | CloudWatch, kept for 30 days |

Every 5 minutes the server checks itself (`server/check.sh`), the site through its public address, and reports to CloudWatch. `infra/live/alerts.tf` holds the alarms and sends their emails through SNS. A server that stops reporting counts as down, so a dead one is noticed too. A bank whose consent ended isn't counted, because only its owner can renew it. All of it fits into what AWS gives for free.

- `infra/live/terraform.tfvars` has the address for the emails (`alert_email = "..."`). It's only on your machine, and AWS asks that address to confirm once.
- Not covered: memory, and errors in the services' logs.

## Local development

**Build and try everything locally, with made-up or copied data, then put it online with a version tag, usually a few finished features together.** The live version is the one with your real data, and the two never sync.

This is where it's heading: Docker Compose runs Postgres, the AWS emulator, the gateway and the services. The web app runs with Vite and sends `/api` to the local gateway, so addresses match production.
