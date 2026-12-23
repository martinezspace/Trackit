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
- Secrets are in Parameter Store (`/trackit/live/`), made by `scripts/deploy.sh`. They aren't in Terraform's state.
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

`scripts/deploy.sh` takes it from `.env`: `LIVE_ENABLE_BANKING_APP_ID` and `LIVE_ENABLE_BANKING_KEY_PATH`. The key goes to Parameter Store and then into a file on the server that only the services can read. Without these two, everything else works and connecting answers 503.

## Putting a version online

```bash
aws login
scripts/deploy.sh              # what's committed
scripts/deploy.sh <version>    # back to one of the last few, only the services
scripts/restore-check.sh       # tries the newest backup on your computer
scripts/update-prices.sh       # newest prices now, instead of at half past midnight
```

It builds the images for the server's ARM processor here, sends them to AWS, starts them, waits until every service answers and then replaces the web app. From GitHub, later, it should go like this:

```mermaid
flowchart LR
    pr[Pull request] --> ci[Build, test,<br/>check Terraform]
    ci --> merge[Merge to main]
    merge --> img[Build images]
    img --> tag[Version tag, e.g. v0.3.0]
    tag --> stg[Temporary staging<br/>and smoke test]
    stg --> ok{You approve}
    ok --> prod[Deploy to production]
    prod --> chk[Health check]
    chk -->|fails| back[Back to the last version]
```

- GitHub gets short-lived AWS access through OIDC. No AWS keys are stored in GitHub.
- Only changed modules are rebuilt.
- Versions follow semantic versioning. 1.0.0 is the end of milestone 5.
- Database migrations must work with both the old and the new version, so going back is always possible.

## Staging

The same Terraform with smaller settings, made-up data and its own address. It's created for a release test and removed afterwards, with a nightly check that removes one that was forgotten. Never copy production data into it.

## Backups and monitoring

| What | How |
|---|---|
| Database | Every night to S3, kept for 30 days. The server can add backups but not delete them. |
| Restore test | Once in milestone 3, then every few months |
| Server | No backup. Terraform and the deployment rebuild it. |
| Alerts | Site down, disk or memory nearly full, failed messages, failed price or bank sync, cost |
| Logs | CloudWatch, kept for 30 days |

## Local development

**Build and try everything locally, with made-up or copied data, then put it online with `scripts/deploy.sh`.** The live version is the one with your real data, and the two never sync.

This is where it's heading: Docker Compose runs Postgres, the AWS emulator, the gateway and the services. The web app runs with Vite and sends `/api` to the local gateway, so addresses match production.
