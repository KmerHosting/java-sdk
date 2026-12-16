<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/KmerHosting/java-sdk/main/.github/assets/logo-inline-white.png">
  <img src="https://raw.githubusercontent.com/KmerHosting/java-sdk/main/.github/assets/logo-inline-blue.png" alt="KmerHosting" height="56">
</picture>

# KmerHosting Java SDK

**Every operation of the KmerHosting API, from Java.**

[![CI](https://github.com/KmerHosting/java-sdk/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/KmerHosting/java-sdk/actions/workflows/ci.yml)
[![Maven Central](https://img.shields.io/maven-central/v/com.kmerhosting/kmerhosting-sdk.svg?logo=apachemaven)](https://central.sonatype.com/artifact/com.kmerhosting/kmerhosting-sdk)
[![License: Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![Java 17+](https://img.shields.io/badge/java-17%2B-ed8b00.svg?logo=openjdk&logoColor=white)](https://openjdk.org)

[API reference](https://api.kmerhosting.com/docs) · [Changelog](CHANGELOG.md)

</div>

---

The official Java client for the [KmerHosting API](https://api.kmerhosting.com/docs). Everything a
customer can do in the KmerHosting Dashboard for their own account: account, support, billing,
credit recharges and pending orders, Domains, Email Hosting, Shared Hosting, LXC and KVM servers,
the partner, reseller and affiliate programs. Synchronous, on `java.net.http` and Jackson.

## Install

```xml
<dependency>
  <groupId>com.kmerhosting</groupId>
  <artifactId>kmerhosting-sdk</artifactId>
  <version>0.5.0</version>
</dependency>
```

## Use

Create an API key in the Dashboard (Settings, API keys) with the scopes you need, then:

```java
var client = new KmerHostingClient(); // reads KMERHOSTING_API_KEY

var services = client.services().list();
var orders = client.billing().orders().list();
var ticket = client.call("support.tickets.create", CallArgs.create().field("subject", "DNS").field("message", "Hello"));
var instance = client.call("lxc.instances.read", CallArgs.create().param("serviceId", "8c1f0d4e-..."));
```

- **Typed methods:** `account()`, `services()`, `domains()` (DNS, search), `email()`, `hosting()`,
  `lxc()`, `kvm()` and `billing()`. Answers are Jackson `JsonNode` envelopes.
- **Every operation:** `client.call(name, CallArgs)` runs any operation by its name or
  `operationId`; `Operations.byTag("billing")` lists them. The full list, with fields and scopes, is
  in the [API reference](https://api.kmerhosting.com/docs).
- **Files:** `client.callRaw("billing.documents.pdf", CallArgs.create().param("documentId", id)).body()`
  holds the bytes as they came.
- **Domain search:** `client.domains().search(List.of("example.com", "example.cm"))` is public, needs
  no key, and takes up to 20 domains, 20 searches a minute per IP.

## Orders and recharges

- **Purchases:** anything paid from the account credit needs the `orders:write` scope, used only from
  the key's allowed IPv4 addresses. `Operations.find(name).orElseThrow().spendsCredit()` tells them
  apart.
- **Pending orders:** a Shared Hosting purchase or a domain registration or transfer made in the
  Dashboard without enough credit waits 14 days. `billing().orders().list()` gives each one with its
  payment link; `billing().orders().pay(token, null)` pays it from the credit.
- **Recharges:** `billing().recharges().create(10, "notchpay", List.of(), null)` returns the payment
  link. A list of ids in `retryOf` retries failed recharges, `billing().recharges().abandon(ids, null)`
  drops them.

## Errors and retries

- **Errors:** `KmerHostingApiException` carries `status()`, `code()` (such as `insufficient_scope` or
  `insufficient_credit`), the message and `requestId()`. A missing path parameter or required field
  throws `IllegalArgumentException` before anything is sent.
- **Retries:** `429`, `502`, `503` and `504` are retried 3 times with backoff, honoring
  `Retry-After`; a change keeps the same `Idempotency-Key`. `KmerHostingRateLimitException` adds
  `retryAfter()`. Pass `RetryPolicy.disabled()` to the full constructor to turn retries off.
- **Keys:** kept in memory only, never logged.

## Development

```bash
mvn verify
python3 -I scripts/sync-operations.py openapi/openapi.json src/main/resources/com/kmerhosting/sdk/operations.json
```

The second command regenerates the operation table from the OpenAPI copy; CI checks that it is up
to date.

## License

[Apache License 2.0](LICENSE). KmerHosting trademarks are not granted by the license.
