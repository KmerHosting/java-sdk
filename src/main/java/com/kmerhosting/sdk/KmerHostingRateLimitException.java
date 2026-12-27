package com.kmerhosting.sdk;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;

/**
 * HTTP 429. {@link #retryAfter()} is the server-suggested wait, or null when none was sent.
 * {@link #quotaExceeded()} tells a per-account operation cap ({@code operation_quota_exceeded}) from the
 * per-minute request limit; the client does not retry a capped operation.
 */
public final class KmerHostingRateLimitException extends KmerHostingApiException {
  /** The error code of an operation that reached its per-account cap. */
  public static final String OPERATION_QUOTA_EXCEEDED = "operation_quota_exceeded";

  private final Duration retryAfter;
  private final Integer limit;
  private final Integer remaining;

  public KmerHostingRateLimitException(String message, String code, String requestId, JsonNode body, Duration retryAfter, Integer limit, Integer remaining) {
    super(message, 429, code, requestId, body);
    this.retryAfter = retryAfter;
    this.limit = limit;
    this.remaining = remaining;
  }

  public Duration retryAfter() { return retryAfter; }
  public Integer limit() { return limit; }
  public Integer remaining() { return remaining; }
  /** True when the operation reached its per-account cap; wait {@link #retryAfter()} before trying again. */
  public boolean quotaExceeded() { return OPERATION_QUOTA_EXCEEDED.equals(code()); }
}
