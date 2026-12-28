package dev.orderflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;

import dev.orderflow.adapter.contract.OrderPlacedMessage;
import dev.orderflow.adapter.in.messaging.OrderPlacedListener;
import dev.orderflow.application.RelayOutbox;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.kafka.KafkaContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** API, concurrency and outbox behaviour against real PostgreSQL and Kafka. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "orderflow.outbox.scheduled=false")
@Import(Containers.class)
class OrderFlowTest {

    @LocalServerPort int port;
    @Autowired JdbcClient jdbc;
    @Autowired RelayOutbox relay;
    @Autowired OrderPlacedListener consumer;
    @Autowired JsonMapper json;
    @Autowired KafkaContainer broker;
    @SuppressWarnings("rawtypes")
    @MockitoSpyBean KafkaTemplate kafka;

    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach
    void cleanSlate() {
        jdbc.sql("TRUNCATE picking_ticket, processed_event, outbox, order_line, orders").update();
        jdbc.sql("UPDATE stock SET available = 20").update();
    }

    @Test
    void placesAnOrderReservingStockAndRecordingTheEventTogether() {
        var response = order(newKey(), body("Ada", "TEE-SAND-M", 2));

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(json.readTree(response.body()).get("totalCents").asInt()).isEqualTo(3600);
        assertThat(stock("TEE-SAND-M")).isEqualTo(18);
        assertThat(count("outbox WHERE published_at IS NULL")).isEqualTo(1);
        assertThat(get("/api/orders").body()).contains("\"Ada\"");
    }

    @Test
    void repeatingAKeyReplaysAndReusingItForSomethingElseIsRejected() {
        String key = newKey();
        var first = order(key, body("Ada", "TEE-SAND-M", 1));
        var again = order(key, body("Ada", "TEE-SAND-M", 1));
        var different = order(key, body("Ada", "TEE-SAND-M", 3));

        assertThat(again.statusCode()).isEqualTo(200);
        assertThat(again.headers().firstValue("Idempotent-Replay")).contains("true");
        assertThat(id(again)).isEqualTo(id(first));
        assertThat(different.statusCode()).isEqualTo(422);
        assertThat(stock("TEE-SAND-M")).isEqualTo(19);
        assertThat(count("outbox")).isEqualTo(1);
    }

    @Test
    void oneShortLineRollsBackTheWholeOrderAndFreesTheKey() {
        jdbc.sql("UPDATE stock SET available = 1 WHERE sku = 'TEE-SAND-M'").update();
        String key = newKey();
        String two = """
                {"customerName":"Ada","lines":[{"sku":"CAP-CLAY-U","quantity":1},{"sku":"TEE-SAND-M","quantity":2}]}""";

        assertThat(order(key, two).statusCode()).isEqualTo(409);
        assertThat(stock("CAP-CLAY-U")).isEqualTo(20);
        assertThat(count("orders")).isZero();
        assertThat(count("outbox")).isZero();
        assertThat(order(key, body("Ada", "TEE-SAND-M", 1)).statusCode()).isEqualTo(201);
    }

    @Test
    void rejectsInvalidInput() {
        assertThat(order(newKey(), body("", "TEE-SAND-M", 1)).statusCode()).isEqualTo(400);
        assertThat(order(newKey(), body("Ada", "TEE-SAND-M", 0)).statusCode()).isEqualTo(400);
        assertThat(order(newKey(), "{\"customerName\":\"Ada\",\"lines\":[]}").statusCode()).isEqualTo(400);
        assertThat(order("short", body("Ada", "TEE-SAND-M", 1)).statusCode()).isEqualTo(400);
        assertThat(order(null, body("Ada", "TEE-SAND-M", 1)).statusCode()).isEqualTo(400);
        assertThat(order(newKey(), body("Ada", "NOPE", 1)).statusCode()).isEqualTo(422);
        assertThat(get("/api/orders/" + UUID.randomUUID()).statusCode()).isEqualTo(404);
        assertThat(count("orders")).isZero();
    }

    @Test
    void concurrentBuyersNeverOversell() throws Exception {
        jdbc.sql("UPDATE stock SET available = 5 WHERE sku = 'JKT-NAVY-M'").update();

        var statuses = race(20, i -> order(newKey(), body("Buyer " + i, "JKT-NAVY-M", 1)).statusCode());

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(5);
        assertThat(statuses).filteredOn(s -> s == 409).hasSize(15);
        assertThat(stock("JKT-NAVY-M")).isZero();
        assertThat(count("outbox")).isEqualTo(5);
    }

    @Test
    void concurrentRetriesOfOneKeyCreateOneOrder() throws Exception {
        String key = newKey();

        var statuses = race(10, i -> order(key, body("Ada", "TEE-INK-L", 1)).statusCode());

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 200).hasSize(9);
        assertThat(stock("TEE-INK-L")).isEqualTo(19);
        assertThat(count("orders")).isEqualTo(1);
    }

    @Test
    void eventSurvivesABrokerFailureThenReachesTheConsumerOnce() throws Exception {
        order(newKey(), body("Ada", "TEE-SAND-M", 1));
        doReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")))
                .when(kafka).send(anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());

        assertThat(relay.publishPending()).isZero();
        assertThat(count("outbox WHERE published_at IS NULL AND attempts = 1")).isEqualTo(1);

        org.mockito.Mockito.reset(kafka);
        assertThat(relay.publishPending()).isEqualTo(1);
        assertThat(relay.publishPending()).isZero();
        awaitCount("picking_ticket", 1);
    }

    @Test
    void redeliveredEventsAreIgnored() throws Exception {
        order(newKey(), body("Ada", "TEE-SAND-M", 1));
        String payload = jdbc.sql("SELECT payload FROM outbox").query(String.class).single();

        consumer.on(payload);
        consumer.on(payload);
        kafka.send(OrderPlacedMessage.TOPIC, "duplicate", payload).get();

        awaitCount("picking_ticket", 1);
        assertThat(count("processed_event")).isEqualTo(1);
    }

    @Test
    void concurrentOrdersListingProductsInOppositeOrderDoNotDeadlock() throws Exception {
        var statuses = race(16, i -> order(newKey(), i % 2 == 0
                ? twoLines("CAP-CLAY-U", "TEE-SAND-M")
                : twoLines("TEE-SAND-M", "CAP-CLAY-U")).statusCode());

        assertThat(statuses).containsOnly(201);
        assertThat(stock("CAP-CLAY-U")).isEqualTo(4);
        assertThat(stock("TEE-SAND-M")).isEqualTo(4);
    }

    @Test
    void racingDifferentRequestsUnderOneKeyAcceptsExactlyOneMeaning() throws Exception {
        String key = newKey();

        var statuses = race(10, i -> order(key, body("Ada", "TEE-INK-L", 1 + i % 2)).statusCode());

        assertThat(statuses).filteredOn(s -> s == 201).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 200).hasSize(4);
        assertThat(statuses).filteredOn(s -> s == 422).hasSize(5);
        assertThat(count("orders")).isEqualTo(1);
    }

    @Test
    void twoRelaysRunningAtOncePublishEveryEventOnce() throws Exception {
        for (int i = 0; i < 15; i++) {
            order(newKey(), body("Ada", "TEE-SAND-M", 1));
        }

        var sent = race(2, i -> relay.publishPending());

        assertThat(sent.stream().mapToInt(Integer::intValue).sum()).isEqualTo(15);
        assertThat(count("outbox WHERE published_at IS NOT NULL AND attempts = 1")).isEqualTo(15);
        awaitCount("picking_ticket", 15);
    }

    /** Contract of the public HTTP API, unchanged from Phase 1. */
    @Test
    void keepsTheJsonShapeOfPhase1() {
        var placed = json.readTree(order(newKey(), body("Ada", "TEE-SAND-M", 1)).body());
        assertThat(placed.propertyNames())
                .containsExactlyInAnyOrder("id", "customerName", "totalCents", "createdAt", "lines");
        assertThat(placed.get("lines").get(0).propertyNames())
                .containsExactlyInAnyOrder("sku", "quantity", "unitPriceCents");

        var item = json.readTree(get("/api/products").body()).get(0);
        assertThat(item.propertyNames()).containsExactlyInAnyOrder("product", "available");
        assertThat(item.get("product").propertyNames())
                .containsExactlyInAnyOrder("sku", "name", "color", "size", "priceCents");

        assertThat(json.readTree(get("/api/pipeline").body()).propertyNames())
                .containsExactlyInAnyOrder("outboxPending", "outboxPublished", "pickingTickets");

        var problem = json.readTree(order(newKey(), body("Ada", "NOPE", 1)).body());
        assertThat(problem.get("status").asInt()).isEqualTo(422);
        assertThat(problem.get("detail").asString()).isEqualTo("Unknown product NOPE");
    }

    @Test
    void anUnreadableMessageEndsOnTheDeadLetterTopic() throws Exception {
        String marker = "not-json-" + UUID.randomUUID();
        kafka.send(OrderPlacedMessage.TOPIC, "poison", marker).get();

        try (var dead = new KafkaConsumer<String, String>(Map.of(
                "bootstrap.servers", broker.getBootstrapServers(),
                "group.id", "dlt-check-" + UUID.randomUUID(),
                "auto.offset.reset", "earliest"), new StringDeserializer(), new StringDeserializer())) {
            dead.subscribe(List.of(OrderPlacedMessage.TOPIC + "-dlt"));
            long deadline = System.nanoTime() + Duration.ofSeconds(60).toNanos();
            boolean parked = false;
            while (!parked && System.nanoTime() < deadline) {
                for (var record : dead.poll(Duration.ofMillis(500))) {
                    parked |= record.value().contains(marker);
                }
            }
            assertThat(parked).isTrue();
        }
    }

    /** Every class, snippet and test named on the architecture page must exist in this build. */
    @Test
    void theArchitecturePageOnlyQuotesCodeThatExists() {
        JsonNode page = json.readTree(get("/architecture.json").body());
        for (String section : List.of("principles", "scenarios")) {
            for (JsonNode entry : page.get(section)) {
                for (String role : List.of("code", "test")) {
                    JsonNode ref = entry.get(role);
                    var source = get("/source/" + ref.get("file").asString());
                    assertThat(source.statusCode()).as(ref.toString()).isEqualTo(200);
                    if (ref.has("snippet")) {
                        assertThat(source.body()).contains("// snippet:" + ref.get("snippet").asString() + "\n");
                    }
                    if (ref.has("member")) {
                        assertThat(source.body()).containsPattern(
                                "\\n +(static )?(void|ArchRule) " + ref.get("member").asString() + "\\(");
                    }
                }
            }
        }
    }

    /** The "Run it" buttons must produce the statuses the page promises. */
    @Test
    void theLiveScenariosReturnTheStatusesTheyAnnounce() {
        jdbc.sql("UPDATE stock SET available = 2 WHERE sku = 'JKT-NAVY-M'").update(); // as in the demo data
        for (JsonNode scenario : json.readTree(get("/architecture.json").body()).get("scenarios")) {
            if (!scenario.has("steps")) {
                continue;
            }
            Map<String, String> keys = new HashMap<>();
            for (JsonNode step : scenario.get("steps")) {
                String key = keys.computeIfAbsent(step.get("key").asString(), k -> newKey());
                assertThat(order(key, json.writeValueAsString(step.get("body"))).statusCode())
                        .as(scenario.get("name").asString())
                        .isEqualTo(step.get("expect").asInt());
            }
        }
    }

    @Test
    void everyPageAndEveryFileItLinksIsServed() {
        var link = java.util.regex.Pattern.compile("(?:src|href)=\"([\\w-]+\\.(?:js|css|html))\"");
        for (String page : List.of("index.html", "architecture.html", "ci.html")) {
            var html = get("/" + page);
            assertThat(html.statusCode()).as(page).isEqualTo(200);
            link.matcher(html.body()).results().forEach(match ->
                    assertThat(get("/" + match.group(1)).statusCode()).as(page + " -> " + match.group(1)).isEqualTo(200));
        }
        assertThat(get("/source/.github/workflows/ci.yml").body()).contains("workflow_dispatch");
    }

    private static String twoLines(String first, String second) {
        return """
                {"customerName":"Ada","lines":[{"sku":"%s","quantity":1},{"sku":"%s","quantity":1}]}"""
                .formatted(first, second);
    }

    private interface Attempt {
        int run(int i) throws Exception;
    }

    private List<Integer> race(int threads, Attempt attempt) throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(threads)) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                int n = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    return attempt.run(n);
                }));
            }
            start.countDown();
            List<Integer> results = new ArrayList<>();
            for (var future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    private void awaitCount(String from, int expected) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (count(from) < expected && System.nanoTime() < deadline) {
            Thread.sleep(100);
        }
        Thread.sleep(1000); // leave time for an unwanted second delivery
        assertThat(count(from)).isEqualTo(expected);
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }

    private static String body(String name, String sku, int quantity) {
        return """
                {"customerName":"%s","lines":[{"sku":"%s","quantity":%d}]}""".formatted(name, sku, quantity);
    }

    private HttpResponse<String> order(String key, String body) {
        var request = HttpRequest.newBuilder(uri("/api/orders"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        return send(request.build());
    }

    private HttpResponse<String> get(String path) {
        return send(HttpRequest.newBuilder(uri(path)).build());
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (java.io.IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private String id(HttpResponse<String> response) {
        JsonNode node = json.readTree(response.body());
        return node.get("id").asString();
    }

    private int stock(String sku) {
        return jdbc.sql("SELECT available FROM stock WHERE sku = ?").param(sku).query(Integer.class).single();
    }

    private int count(String from) {
        return jdbc.sql("SELECT count(*) FROM " + from).query(Integer.class).single();
    }
}
