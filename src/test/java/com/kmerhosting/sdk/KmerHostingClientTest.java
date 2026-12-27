package com.kmerhosting.sdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class KmerHostingClientTest {
  private static final String ID = "22222222-2222-4222-8222-222222222222";
  private static final String RECORD_ID = "33333333-3333-4333-8333-333333333333";

  private record Operation(String name, String method, String path, Runnable invoke, String bodyPart) {}

  @Test
  void requiresAnApiKey() {
    assertThrows(IllegalArgumentException.class, () -> new KmerHostingClient(""));
  }

  @Test
  void searchesDomainsOnThePublicServiceWithoutTheApiKey() throws IOException {
    List<String> seen = new ArrayList<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> {
      seen.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getRawPath() + "?" + exchange.getRequestURI().getRawQuery()
          + " auth=" + exchange.getRequestHeaders().containsKey("Authorization"));
      byte[] body = "{\"results\":[{\"domainName\":\"example.com\"},{\"domainName\":\"example.cm\"}]}".getBytes();
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.sendResponseHeaders(200, body.length);
      exchange.getResponseBody().write(body);
      exchange.close();
    });
    server.start();
    try {
      String local = "http://127.0.0.1:" + server.getAddress().getPort();
      KmerHostingClient client = new KmerHostingClient("kh_live_test", "http://127.0.0.1:1", Duration.ofSeconds(5), HttpClient.newHttpClient(), new ObjectMapper(), local + "/");
      assertEquals(2, client.domains().search(List.of("example.com", " example.cm ")).path("results").size());
      assertEquals(List.of("GET /api/domain-search?domains=example.com%2Cexample.cm auth=false"), seen);
      assertThrows(IllegalArgumentException.class, () -> client.domains().search(List.of()));
      List<String> tooMany = new ArrayList<>();
      for (int i = 0; i < 21; i++) tooMany.add("d" + i + ".com");
      assertThrows(IllegalArgumentException.class, () -> client.domains().search(tooMany));
    } finally {
      server.stop(0);
    }
  }

  @Test
  void mapsEveryPublicOperationToTheApiContract() throws IOException {
    List<String> requests = new ArrayList<>();
    AtomicBoolean errorMode = new AtomicBoolean(false);
    AtomicBoolean malformedMode = new AtomicBoolean(false);
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> respond(exchange, requests, errorMode, malformedMode));
    server.start();
    try {
      int port = server.getAddress().getPort();
      KmerHostingClient client = new KmerHostingClient(
          "kh_live_test",
          "http://127.0.0.1:" + port,
          Duration.ofSeconds(5),
          HttpClient.newHttpClient(),
          new ObjectMapper());

      List<Operation> operations = List.of(
          new Operation("account.get", "GET", "/v1/account", () -> client.account().get(), null),
          new Operation("account.apiUsage", "GET", "/v1/account/api-usage", () -> client.account().apiUsage(), null),
          new Operation("services.list", "GET", "/v1/services", () -> client.services().list(), null),
          new Operation("services.get", "GET", "/v1/services/" + ID, () -> client.services().get(ID), null),
          new Operation("domains.list", "GET", "/v1/domains", () -> client.domains().list(), null),
          new Operation("domains.get", "GET", "/v1/domains/" + ID, () -> client.domains().get(ID), null),
          new Operation("domains.dns.list", "GET", "/v1/domains/" + ID + "/dns", () -> client.domains().dns().list(ID), null),
          new Operation("domains.dns.create", "POST", "/v1/domains/" + ID + "/dns", () -> client.domains().dns().create(ID, java.util.Map.of("type", "A"), "dns-create-1"), "\"type\":\"A\""),
          new Operation("domains.dns.update", "PUT", "/v1/domains/" + ID + "/dns/" + RECORD_ID, () -> client.domains().dns().update(ID, RECORD_ID, java.util.Map.of("content", "192.0.2.1"), "dns-update-1"), "192.0.2.1"),
          new Operation("domains.dns.delete", "DELETE", "/v1/domains/" + ID + "/dns/" + RECORD_ID, () -> client.domains().dns().delete(ID, RECORD_ID, "dns-delete-1"), null),
          new Operation("domains.autoRenew", "PUT", "/v1/domains/" + ID + "/auto-renew", () -> client.domains().setAutoRenew(ID, true, "domain-renew-1"), "\"enabled\":true"),
          new Operation("domains.nameservers", "PUT", "/v1/domains/" + ID + "/nameservers", () -> client.domains().setNameservers(ID, List.of("ns1.example.test", "ns2.example.test"), "domain-ns-1"), "ns1.example.test"),
          new Operation("email.listServices", "GET", "/v1/email/services", () -> client.email().listServices(), null),
          new Operation("email.provision", "POST", "/v1/email/services/" + ID + "/provision", () -> client.email().provision(ID, "email-provision-1"), null),
          new Operation("email.syncDns", "POST", "/v1/email/services/" + ID + "/dns/sync", () -> client.email().syncDns(ID, "email-sync-1"), null),
          new Operation("hosting.listServices", "GET", "/v1/hosting/services", () -> client.hosting().listServices(), null),
          new Operation("hosting.stats", "GET", "/v1/hosting/services/" + ID + "/stats", () -> client.hosting().stats(ID), null),
          new Operation("hosting.panelAccess", "POST", "/v1/hosting/services/" + ID + "/panel-access", () -> client.hosting().createPanelAccess(ID, "filemanager", "hosting-panel-1"), "filemanager"),
          new Operation("lxc.list", "GET", "/v1/lxc/instances", () -> client.lxc().list(), null),
          new Operation("lxc.usage", "GET", "/v1/lxc/usage", () -> client.lxc().usage(), null),
          new Operation("lxc.get", "GET", "/v1/lxc/instances/" + ID, () -> client.lxc().get(ID), null),
          new Operation("lxc.metrics", "GET", "/v1/lxc/instances/" + ID + "/metrics", () -> client.lxc().metrics(ID), null),
          new Operation("lxc.action", "POST", "/v1/lxc/instances/" + ID + "/actions", () -> client.lxc().action(ID, "restart", "lxc-action-1"), "restart"),
          new Operation("lxc.snapshots.list", "GET", "/v1/lxc/instances/" + ID + "/snapshots", () -> client.lxc().listSnapshots(ID), null),
          new Operation("lxc.snapshots.mutate", "POST", "/v1/lxc/instances/" + ID + "/snapshots", () -> client.lxc().snapshot(ID, "create", "before-upgrade", "lxc-snapshot-1"), "before-upgrade"),
          new Operation("lxc.password", "POST", "/v1/lxc/instances/" + ID + "/password", () -> client.lxc().changePassword(ID, "Safe-password-123", "lxc-password-1"), "Safe-password-123"),
          new Operation("lxc.reinstall", "POST", "/v1/lxc/instances/" + ID + "/reinstall", () -> client.lxc().reinstall(ID, "ubuntu-24.04", "lxc-reinstall-1"), "ubuntu-24.04"),
          new Operation("lxc.terminal", "POST", "/v1/lxc/instances/" + ID + "/terminal-ticket", () -> client.lxc().createTerminalTicket(ID, "lxc-terminal-1"), null),
          new Operation("lxc.auto-renew", "PUT", "/v1/lxc/instances/" + ID + "/auto-renew", () -> client.lxc().setAutoRenew(ID, true, "lxc-auto-renew-1"), "true"),
          new Operation("lxc.billing-period", "PUT", "/v1/lxc/instances/" + ID + "/billing-period", () -> client.lxc().setBillingPeriod(ID, 3, "lxc-billing-1"), "3"),
          new Operation("kvm.list", "GET", "/v1/kvm/instances", () -> client.kvm().list(), null),
          new Operation("kvm.get", "GET", "/v1/kvm/instances/" + ID, () -> client.kvm().get(ID), null),
          new Operation("kvm.action", "POST", "/v1/kvm/instances/" + ID + "/actions", () -> client.kvm().action(ID, KvmAction.RESTART, "kvm-action-1"), "restart"),
          new Operation("kvm.autoRenew", "PUT", "/v1/kvm/instances/" + ID + "/auto-renew", () -> client.kvm().setAutoRenew(ID, true, "kvm-renew-1"), "\"enabled\":true"),
          new Operation("kvm.password", "POST", "/v1/kvm/instances/" + ID + "/password", () -> client.kvm().resetPassword(ID, "Safe-password-123", "kvm-password-1"), "Safe-password-123"),
          new Operation("kvm.renew", "POST", "/v1/kvm/instances/" + ID + "/renew", () -> client.kvm().renew(ID, 3, "kvm-renew-service-1"), "3"),
          new Operation("kvm.cancel", "POST", "/v1/kvm/instances/" + ID + "/cancel", () -> client.kvm().cancel(ID, "kvm-cancel-1"), null),
          new Operation("kvm.keep", "POST", "/v1/kvm/instances/" + ID + "/keep-service", () -> client.kvm().keepService(ID, "kvm-keep-1"), null),
          new Operation("kvm.snapshots.list", "GET", "/v1/kvm/instances/" + ID + "/snapshots", () -> client.kvm().snapshots().list(ID), null),
          new Operation("kvm.snapshots.create", "POST", "/v1/kvm/instances/" + ID + "/snapshots", () -> client.kvm().snapshots().create(ID, java.util.Map.of("name", "test", "description", "snapshot"), "snapshot-create-1"), "snapshot"),
          new Operation("kvm.snapshots.update", "PATCH", "/v1/kvm/instances/" + ID + "/snapshots/" + RECORD_ID, () -> client.kvm().snapshots().update(ID, RECORD_ID, java.util.Map.of("name", "renamed"), "snapshot-update-1"), "renamed"),
          new Operation("kvm.snapshots.delete", "DELETE", "/v1/kvm/instances/" + ID + "/snapshots/" + RECORD_ID, () -> client.kvm().snapshots().delete(ID, RECORD_ID, "snapshot-delete-1"), null),
          new Operation("kvm.snapshots.rollback", "POST", "/v1/kvm/instances/" + ID + "/snapshots/rollback", () -> client.kvm().snapshots().rollback(ID, RECORD_ID, "snapshot-rollback-1"), RECORD_ID),
          new Operation("billing.orders.list", "GET", "/v1/billing/orders", () -> client.billing().orders().list(), null),
          new Operation("billing.orders.pay", "POST", "/v1/billing/orders/pay", () -> client.billing().orders().pay("pay-token", "order-pay-1"), "\"token\":\"pay-token\""),
          new Operation("billing.recharges.list", "GET", "/v1/billing/recharges", () -> client.billing().recharges().list(), null),
          new Operation("billing.recharges.create", "POST", "/v1/billing/recharges", () -> client.billing().recharges().create(10, "notchpay", List.of(ID), null), "\"retryOf\":[\"" + ID + "\"]"),
          new Operation("billing.recharges.status", "GET", "/v1/billing/recharges/INV-1", () -> client.billing().recharges().status("INV-1"), null),
          new Operation("billing.recharges.abandon", "POST", "/v1/billing/recharges/abandon", () -> client.billing().recharges().abandon(List.of(ID), null), "\"topupIds\":[\"" + ID + "\"]")
      );

      for (Operation operation : operations) {
        operation.invoke().run();
        String request = requests.get(requests.size() - 1);
        assertTrue(request.startsWith(operation.method() + " " + operation.path() + " "), operation.name());
        assertTrue(request.contains("Authorization: Bearer kh_live_test"), operation.name());
        if (operation.method().equals("GET")) {
          assertTrue(!request.toLowerCase(Locale.ROOT).contains("idempotency-key:"), operation.name());
        } else {
          assertTrue(request.toLowerCase(Locale.ROOT).contains("idempotency-key:"), operation.name());
        }
        if (operation.bodyPart() != null) assertTrue(request.contains(operation.bodyPart()), () -> operation.name() + " request=" + request);
      }
      assertEquals(49, requests.size());

      errorMode.set(true);
      KmerHostingApiException error = assertThrows(KmerHostingApiException.class, () -> client.account().get());
      assertEquals(403, error.status());
      assertEquals("insufficient_scope", error.code());
      assertEquals("request-1", error.requestId());
      assertEquals("The scope is missing.", error.getMessage());
      assertNotNull(error.body());

      malformedMode.set(true);
      KmerHostingApiException malformed = assertThrows(KmerHostingApiException.class, () -> client.account().get());
      assertEquals(502, malformed.status());
      assertEquals("request_failed", malformed.code());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void retriesRateLimitsAndGatewayErrorsReusingTheIdempotencyKey() throws IOException {
    List<String> keys = new ArrayList<>();
    AtomicInteger calls = new AtomicInteger();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> {
      keys.add(String.valueOf(exchange.getRequestHeaders().getFirst("Idempotency-Key")));
      int n = calls.incrementAndGet();
      if (n == 1) exchange.getResponseHeaders().add("Retry-After", "2");
      String response = n <= 2 ? "{\"error\":{\"code\":\"rate_limit_exceeded\",\"message\":\"slow down\"}}" : "{\"data\":{\"ok\":true},\"request_id\":\"r2\"}";
      exchange.getRequestBody().readAllBytes();
      exchange.sendResponseHeaders(n == 1 ? 429 : n == 2 ? 502 : 202, response.getBytes().length);
      exchange.getResponseBody().write(response.getBytes());
      exchange.close();
    });
    server.start();
    try {
      List<Duration> waits = new ArrayList<>();
      KmerHostingClient client = new KmerHostingClient("kh_live_test", "http://127.0.0.1:" + server.getAddress().getPort(), Duration.ofSeconds(5),
          HttpClient.newHttpClient(), new ObjectMapper(), "http://127.0.0.1:1", RetryPolicy.defaults().withSleeper(waits::add));
      client.kvm().action(ID, KvmAction.RESTART, null);
      assertEquals(3, calls.get());
      assertEquals(1, keys.stream().distinct().count());
      assertTrue(!keys.get(0).equals("null"));
      assertTrue(waits.get(0).toMillis() >= 2000 && waits.get(0).toMillis() <= 2300);
      assertTrue(waits.get(1).toMillis() <= 1000);
    } finally {
      server.stop(0);
    }
  }

  @Test
  void throwsRateLimitExceptionWithRetryAfterAndCanDisableRetries() throws IOException {
    AtomicInteger calls = new AtomicInteger();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> {
      calls.incrementAndGet();
      exchange.getResponseHeaders().add("Retry-After", "7");
      exchange.getResponseHeaders().add("X-RateLimit-Limit", "60");
      exchange.getResponseHeaders().add("X-RateLimit-Remaining", "0");
      String response = "{\"error\":{\"code\":\"rate_limit_exceeded\",\"message\":\"slow down\",\"request_id\":\"r1\"}}";
      exchange.sendResponseHeaders(429, response.getBytes().length);
      exchange.getResponseBody().write(response.getBytes());
      exchange.close();
    });
    server.start();
    try {
      String base = "http://127.0.0.1:" + server.getAddress().getPort();
      KmerHostingClient client = new KmerHostingClient("kh_live_test", base, Duration.ofSeconds(5), HttpClient.newHttpClient(), new ObjectMapper(), "http://127.0.0.1:1", RetryPolicy.defaults().withSleeper(d -> { }));
      KmerHostingRateLimitException error = assertThrows(KmerHostingRateLimitException.class, () -> client.account().get());
      assertEquals(3, calls.get());
      assertEquals(Duration.ofSeconds(7), error.retryAfter());
      assertEquals(60, error.limit());
      assertEquals(429, error.status());
      assertEquals("rate_limit_exceeded", error.code());
      assertTrue(error instanceof KmerHostingApiException);

      calls.set(0);
      KmerHostingClient single = new KmerHostingClient("kh_live_test", base, Duration.ofSeconds(5), HttpClient.newHttpClient(), new ObjectMapper(), "http://127.0.0.1:1", RetryPolicy.disabled());
      assertThrows(KmerHostingRateLimitException.class, () -> single.account().get());
      assertEquals(1, calls.get());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void doesNotRetryAnOperationQuotaAndExposesRetryAfter() throws IOException {
    AtomicInteger calls = new AtomicInteger();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> {
      calls.incrementAndGet();
      exchange.getRequestBody().readAllBytes();
      exchange.getResponseHeaders().add("Retry-After", "3600");
      String response = "{\"error\":{\"code\":\"operation_quota_exceeded\",\"message\":\"Daily cap reached.\",\"request_id\":\"r3\"}}";
      exchange.sendResponseHeaders(429, response.getBytes().length);
      exchange.getResponseBody().write(response.getBytes());
      exchange.close();
    });
    server.start();
    try {
      List<Duration> waits = new ArrayList<>();
      KmerHostingClient client = new KmerHostingClient("kh_live_test", "http://127.0.0.1:" + server.getAddress().getPort(), Duration.ofSeconds(5),
          HttpClient.newHttpClient(), new ObjectMapper(), "http://127.0.0.1:1", RetryPolicy.defaults().withSleeper(waits::add));
      KmerHostingRateLimitException error = assertThrows(KmerHostingRateLimitException.class, () -> client.lxc().reinstall(ID, "ubuntu-24.04", null));
      assertEquals(1, calls.get());
      assertTrue(waits.isEmpty());
      assertTrue(error.quotaExceeded());
      assertEquals("operation_quota_exceeded", error.code());
      assertEquals(Duration.ofHours(1), error.retryAfter());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void freePlansStayInTheDashboard() throws IOException {
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> {
      exchange.getRequestBody().readAllBytes();
      String response = "{\"error\":{\"code\":\"free_plan_dashboard_only\",\"message\":\"Free plans are managed in the Dashboard.\"}}";
      exchange.sendResponseHeaders(403, response.getBytes().length);
      exchange.getResponseBody().write(response.getBytes());
      exchange.close();
    });
    server.start();
    try {
      KmerHostingClient client = new KmerHostingClient("kh_live_test", "http://127.0.0.1:" + server.getAddress().getPort(), Duration.ofSeconds(5), HttpClient.newHttpClient(), new ObjectMapper());
      KmerHostingApiException error = assertThrows(KmerHostingApiException.class, () -> client.lxc().action(ID, "restart", null));
      assertEquals(403, error.status());
      assertEquals("free_plan_dashboard_only", error.code());
      assertTrue(!(error instanceof KmerHostingRateLimitException));
    } finally {
      server.stop(0);
    }
  }

  @Test
  void runsAnyOperationByName() throws IOException {
    List<String> seen = new ArrayList<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> {
      String body = new String(exchange.getRequestBody().readAllBytes());
      String query = exchange.getRequestURI().getRawQuery();
      seen.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getRawPath() + (query == null ? "" : "?" + query)
          + " auth=" + exchange.getRequestHeaders().containsKey("Authorization")
          + " key=" + exchange.getRequestHeaders().containsKey("Idempotency-Key") + " " + body);
      boolean pdf = exchange.getRequestURI().getRawPath().endsWith("/pdf");
      byte[] response = (pdf ? "%PDF-1.7" : "{\"data\":{\"ok\":true}}").getBytes();
      exchange.getResponseHeaders().add("Content-Type", pdf ? "application/pdf" : "application/json");
      exchange.sendResponseHeaders(200, response.length);
      exchange.getResponseBody().write(response);
      exchange.close();
    });
    server.start();
    try {
      KmerHostingClient client = new KmerHostingClient("kh_live_test", "http://127.0.0.1:" + server.getAddress().getPort(), Duration.ofSeconds(5), HttpClient.newHttpClient(), new ObjectMapper());
      assertTrue(client.call("lxc.instances.read", CallArgs.create().param("serviceId", "a b/c")).path("data").path("ok").asBoolean());
      client.call("billing.orders.list", CallArgs.create().field("status", "pending"));
      client.call("billing.orders.pay", CallArgs.create().field("token", "t"));
      client.call("health");
      RawResponse pdf = client.callRaw("billing.documents.pdf", CallArgs.create().param("documentId", "INV-1"));
      assertEquals("%PDF-1.7", new String(pdf.body()));
      assertEquals("application/pdf", pdf.contentType());
      assertEquals(List.of(
          "GET /v1/lxc/instances/a%20b%2Fc auth=true key=false ",
          "GET /v1/billing/orders?status=pending auth=true key=false ",
          "POST /v1/billing/orders/pay auth=true key=true {\"token\":\"t\"}",
          "GET /health auth=false key=false ",
          "GET /v1/billing/documents/INV-1/pdf auth=true key=false "), seen);

      assertTrue(assertThrows(IllegalArgumentException.class, () -> client.call("billing.orders.pay")).getMessage().contains("the field token is required"));
      assertTrue(assertThrows(IllegalArgumentException.class, () -> client.call("lxc.instances.read")).getMessage().contains("the path parameter serviceId is missing"));
      assertTrue(assertThrows(IllegalArgumentException.class, () -> client.call("no.such.operation")).getMessage().contains("Unknown KmerHosting operation"));
      assertEquals(5, seen.size());
    } finally {
      server.stop(0);
    }
  }

  @Test
  void theOperationTableMatchesTheOpenApiCopy() throws IOException {
    com.fasterxml.jackson.databind.JsonNode spec = new ObjectMapper().readTree(new java.io.File("openapi/openapi.json"));
    List<String> inSpec = new ArrayList<>();
    spec.path("paths").fields().forEachRemaining(path -> path.getValue().fields().forEachRemaining(method -> {
      if (List.of("get", "post", "put", "patch", "delete").contains(method.getKey())) {
        inSpec.add(method.getKey().toUpperCase(Locale.ROOT) + " " + path.getKey() + " " + method.getValue().path("operationId").asText());
      }
    }));
    List<String> inTable = new ArrayList<>(Operations.all().stream().map(op -> op.method() + " " + op.path() + " " + op.id()).toList());
    java.util.Collections.sort(inSpec);
    java.util.Collections.sort(inTable);
    assertEquals(inSpec, inTable);
    assertTrue(Operations.find("billing.orders.pay").orElseThrow().spendsCredit());
    assertTrue(!Operations.find("billing.recharges.create").orElseThrow().spendsCredit());
    assertTrue(Operations.byTag("billing").stream().anyMatch(op -> op.name().equals("billing.orders.list")));
    assertEquals(231, Operations.all().size());
    assertTrue(Operations.find("lxc.usage").isPresent());
    for (String removed : List.of("referral.attach", "support.tickets.rate", "billing.refunds.create", "partner.activate", "affiliate.payouts.request")) {
      assertTrue(Operations.find(removed).isEmpty(), removed);
    }
  }

  private static void respond(HttpExchange exchange, List<String> requests, AtomicBoolean errorMode, AtomicBoolean malformedMode) throws IOException {
    String body = new String(exchange.getRequestBody().readAllBytes());
    String headers = exchange.getRequestHeaders().entrySet().stream()
        .map(entry -> entry.getKey() + ": " + String.join(",", entry.getValue()))
        .collect(Collectors.joining("; "));
    requests.add(exchange.getRequestMethod() + " " + URI.create(exchange.getRequestURI().toString()).getPath() + " " + headers + " " + body);
    int status = malformedMode.get() ? 502 : (errorMode.get() ? 403 : (exchange.getRequestMethod().equals("GET") ? 200 : 202));
    String response = malformedMode.get()
        ? "upstream unavailable"
        : errorMode.get()
        ? "{\"error\":{\"code\":\"insufficient_scope\",\"message\":\"The scope is missing.\",\"request_id\":\"request-1\"}}"
        : "{\"data\":{\"ok\":true},\"request_id\":\"test\"}";
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, response.getBytes().length);
    exchange.getResponseBody().write(response.getBytes());
    exchange.close();
  }
}
