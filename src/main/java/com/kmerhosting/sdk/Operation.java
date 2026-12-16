package com.kmerhosting.sdk;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * One operation of the KmerHosting API, from the table generated from its OpenAPI document.
 * {@code scope} is null for public operations.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Operation(
    String name,
    String id,
    String method,
    String path,
    String tag,
    String summary,
    String scope,
    boolean write,
    @JsonProperty("public") boolean isPublic,
    List<String> params,
    List<Field> query,
    List<Field> fields) {

  /** A query member or body field, with its JSON type. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Field(String name, String type, boolean required) {}

  /** Paid from the account credit: needs the {@code orders:write} scope. */
  public boolean spendsCredit() {
    return "orders:write".equals(scope);
  }
}
