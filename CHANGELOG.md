# Changelog

## 0.7.0

- Follows the API: 240 operations. New for LXC servers: daily backups (`lxc.backups.list`, `quote`, `enable`, `disable`, `run`, `restore`) and rescue mode (`lxc.rescue.read`, `start`, `leave`).
- `support.tickets.create` takes a `priority` (`low`, `medium` or `high`) and the `serviceId` of the service concerned. `recipient` is documented as required.

## 0.6.0

- Follows the API anti-abuse limits: 231 operations. Support ticket rating, referral attach, refund requests, partner activation and affiliate payout requests are no longer offered through the API.
- New LXC usage read (`GET /v1/lxc/usage`): the last saved measure and the traffic of the current billing period of each server.
- A `429 operation_quota_exceeded` answer is not retried automatically; its `Retry-After` is kept on the error. Free plans are refused through the API (`403 free_plan_dashboard_only`).

## 0.5.0

- Every operation of the API (235): `client.call(name, CallArgs)` and `client.callRaw()` for files, with `Operations.all()`, `find()`, `byTag()` and `Operation.spendsCredit()`.
- New `billing()` resource: pending orders (`orders().list()`, `pay()`) and credit recharges (`recharges().list()`, `create()` with `retryOf`, `status()`, `abandon()`).
- OpenAPI copy aligned with the live API; the operation table is generated from it by `scripts/sync-operations.py`.

## 0.4.0

- Automatic retries for 429, 502, 503 and 504 (3 attempts by default) with exponential backoff and jitter; `Retry-After` is honored.
- Mutating calls reuse the same `Idempotency-Key` on every attempt.
- New `KmerHostingRateLimitException` (extends `KmerHostingApiException`, which is no longer `final`) with `retryAfter()`, `limit()` and `remaining()`.
- New `RetryPolicy` and a constructor overload that accepts it; existing constructors are unchanged.
- OpenAPI copy updated with 429 responses.

## 0.3.1

- Public domain search and spec aligned with the live API.
