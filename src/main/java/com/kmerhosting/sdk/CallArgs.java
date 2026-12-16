package com.kmerhosting.sdk;

import java.util.LinkedHashMap;
import java.util.Map;

/** The arguments of {@link KmerHostingClient#call}: path parameters, query members, body fields and the idempotency key. */
public final class CallArgs {
  final Map<String, String> params = new LinkedHashMap<>();
  final Map<String, Object> query = new LinkedHashMap<>();
  final Map<String, Object> body = new LinkedHashMap<>();
  String idempotencyKey;

  private CallArgs() {}

  public static CallArgs create() {
    return new CallArgs();
  }

  /** A path parameter, such as {@code serviceId}. */
  public CallArgs param(String name, String value) {
    params.put(name, value);
    return this;
  }

  /** A query member. For a GET, body fields go to the query too. */
  public CallArgs query(String name, Object value) {
    query.put(name, value);
    return this;
  }

  /** One body field. */
  public CallArgs field(String name, Object value) {
    body.put(name, value);
    return this;
  }

  /** Every body field at once. */
  public CallArgs body(Map<String, ?> fields) {
    body.putAll(fields);
    return this;
  }

  /** Reused for a change; one is made when omitted. */
  public CallArgs idempotencyKey(String key) {
    idempotencyKey = key;
    return this;
  }
}
