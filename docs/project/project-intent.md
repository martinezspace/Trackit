# Project intent

%% Write freely: rough notes, bullets or Polish are all fine. Skip or delete any section that doesn't help. Text between double percent signs is a prompt, hidden in reading view. %%

## Why TrackIt exists

%% What problem does it solve, and why build it rather than use an existing app? Is it for your own use, a portfolio or learning project, a product, or a mix? %%

## Who uses it

%% Just you, your household, or the public? This decides how much auth, multi-user support and bank-data compliance matter. %%

## What it should do

%% Walk through using the finished app. What do you open it for, and what do you see first? %%

### Must have

### Nice to have

### Out of scope

## Where I left off

%% What were you working on when you stopped, what was next, and why did you pause? Anything you remember being unhappy with? %%

## What has changed since

%% Any goals, technologies or constraints you now see differently? %%

## Decisions to confirm

%% These are places where the code and the design diagram disagree or stop short. A one-line answer each is enough. %%

- **Bank provider:** the diagram says GoCardless, the code uses Tink. Is Tink final?
- **Authentication:** there is a schema for a custom AuthService, but Docker Compose runs Keycloak and neither is connected. Which one?
- **Frontend:** the diagram has a web app, but none exists here. What should it be built with, and should it live in this repo?
- **Communication between services:** the diagram shows SQS, code comments mention Kafka, and analytics currently calls the other services over HTTP. Which is the target?
- **Service split:** are separate services a goal in themselves (for learning, say), or would a simpler setup be acceptable?
- **Hosting:** is AWS still the plan, and is there a monthly budget?
- **Currencies:** accounts can be in PLN, EUR and others, but totals are summed without conversion. What should the main currency be?
- **Brokers and banks:** XTB, Trading212 and Nationale-Nederlanden PPK imports work. Are mBank and BOSSA still needed?

## What "done" looks like

%% What would make you call the first version finished? Is there a deadline? %%
