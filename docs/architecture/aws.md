# AWS setup

How TrackIt runs in production and how code gets there. Built in milestone 3, all described in Terraform under `infra/`. Region: Stockholm (`eu-north-1`).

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

`infra/account` holds what's needed once: emails when a month costs more than $10, $30 and $60 (counted without credits), and the login pool for your own machine. `terraform.tfvars` has the address for those emails (`alert_email = "..."`). It and Terraform's state are only on your machine for now, and the state has to move to S3 before anything is deployed.

## What runs where

```mermaid
flowchart LR
    dns[Route 53<br/>your domain] --> cf[CloudFront]
    cf --> s3[(S3<br/>web app)]
    cf -->|"/api"| ec2
    subgraph vpc [Private network]
        ec2[EC2 server<br/>gateway + 4 services]
        rds[(RDS Postgres)]
        ec2 --> rds
    end
    ec2 --> sqs[EventBridge + SQS]
    sqs --> lam[price-worker]
    ec2 --> up[(S3<br/>uploads, 30 days)]
```

- The web app and API share one domain, so no cross-origin setup is needed.
- The server accepts traffic only from CloudFront. The database accepts traffic only from the server.
- There is no SSH. Access goes through AWS Session Manager, which needs no open port.
- There is no NAT gateway or load balancer, because each would cost more than the server.

**The trade-off:** one server means a short interruption during deployments and an outage if it fails. That's fine for an invite-only app, and all lasting data is in RDS and S3. Moving to ECS later uses the same containers.

## Cost

Rough monthly cost once the AWS credits run out, always on and without discounts:

| Item | Start: 2 GB server | With Social: 4 GB server |
|---|---|---|
| Server (t4g.small / t4g.medium) | $13 | $25 |
| Database (db.t4g.micro) | $12 | $12 |
| Disks for both | $4 | $4 |
| Public IP address | $4 | $4 |
| Domain zone, logs and backups | $1-2 | $1-2 |
| CloudFront, Cognito, SQS, Lambda | about $0 | about $0 |
| **Total** | **about $34** | **about $47** |

Add roughly $10-15 a year for the domain. Server, database, disk (20 GB each) and address prices are AWS's for Stockholm on 22 December 2026, without tax. The rest are estimates.

The plan said $30-45. Ways to bring it down:

1. **Start with 2 GB** and limit each service's memory. A first measurement, idle and without limits, was 300-480 MB per service, so three need about 1.1 GB. That's tight but possible. Measure again under real use in milestone 2.
2. **Commit to one year** once the size is settled. Discounts are typically around a third.
3. **Run Postgres on the server**, saving about $14, so about $33 with 4 GB. You then own backups and restores.

New accounts get $100 in credits, plus up to $100 more, valid for 12 months. The free plan ends after 6 months or when the credits run out, and it isn't meant for sensitive data. Use the paid plan before storing anyone else's data. Credits still apply there.

On the free plan nothing is charged at all. Budget alerts are set up.

## From commit to production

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
| Database | Automatic daily backups with point-in-time recovery |
| Restore test | Once in milestone 3, then every few months |
| Server | No backup. Terraform and the deployment rebuild it. |
| Alerts | Site down, disk or memory nearly full, failed messages, failed price or bank sync, cost |
| Logs | CloudWatch, kept for 30 days |

## Local development

Docker Compose runs Postgres, the AWS emulator, the gateway and the services. The web app runs with Vite and sends `/api` to the local gateway, so addresses match production.
