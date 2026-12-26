
package com.nirmala.deliveryndrrescue.tms;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Component
public class TmsNdrClient {

    private static final int PER_PAGE = 50;
    private static final int MAX_RETRIES = 3;
    private static final long RATE_LIMIT_DELAY_MS = 2100;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Duration requestTimeout;
    private final String baseUrl;
    private final String apiKey;

    @Autowired
    public TmsNdrClient(ObjectMapper objectMapper) {
        this(
            objectMapper,
            System.getenv("TMS_BASE_URL"),
            System.getenv("TMS_API_KEY")
        );
    }

    public TmsNdrClient(
            ObjectMapper objectMapper,
            String baseUrl,
            String apiKey) {
        this(objectMapper, baseUrl, apiKey, Duration.ofSeconds(90));
    }

    public TmsNdrClient(
            ObjectMapper objectMapper,
            String baseUrl,
            String apiKey,
            Duration requestTimeout) {

        this.objectMapper = objectMapper;
        this.baseUrl = baseUrl == null ? null : baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.requestTimeout = requestTimeout;

        if (this.baseUrl == null || this.baseUrl.isBlank()
                || apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                "TMS_BASE_URL or TMS_API_KEY environment variable is missing"
            );
        }

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20))
                .build();
    }

    public ArrayNode fetchAllOpenNdr() throws Exception {

        ArrayNode allRecords = objectMapper.createArrayNode();

        int page = 1;
        Integer nextPage;

        do {
            String path = "/v1/ndr?status=open&page="
                    + page + "&per_page=" + PER_PAGE;

            JsonNode response = sendRequest(path, "GET", null, null);
            JsonNode records = response.path("data");

            if (!records.isArray()) {
                throw new IOException(
                    "Invalid NDR response: data is missing"
                );
            }

            allRecords.addAll((ArrayNode) records);

            nextPage = response.hasNonNull("next_page")
                    ? response.get("next_page").asInt()
                    : null;

            System.out.println(
                "Fetched NDR page " + page
                + " | Records: " + records.size()
                + " | Total: " + allRecords.size()
            );

            if (nextPage != null) {
                TimeUnit.MILLISECONDS.sleep(RATE_LIMIT_DELAY_MS);
            }

            page = nextPage == null ? 0 : nextPage;

        } while (page != 0);

        return allRecords;
    }

    public JsonNode getShipmentDetails(String awb) throws Exception {
        validateValue(awb, "AWB");

        return sendRequest(
            "/v1/shipments/" + encode(awb),
            "GET", null, null
        );
    }

    // Fetch NDR using the API key supplied in the evaluation request.
    public JsonNode getNdrByAwb(
            String awb,
            String requestApiKey) throws Exception {

        validateValue(awb, "AWB");
        validateValue(requestApiKey, "TMS API key");

        String path = "/v1/ndr?awb=" + encode(awb);

        return sendRequest(
            path, "GET", null, null, requestApiKey
        );
    }

    public JsonNode checkPincode(String pincode) throws Exception {

        if (pincode == null || !pincode.matches("\\d{6}")) {
            throw new IllegalArgumentException("Invalid 6-digit pincode");
        }

                return sendRequest(
            "/v1/pincodes/" + encode(pincode),
            "GET", null, null
        );
    }

            public JsonNode reattempt(
            String awb,
            String date,
            String slot,
            String note,
            String idempotencyKey,
            String requestApiKey) throws Exception {

        validateValue(awb, "AWB");
        validateValue(date, "Delivery date");
        validateValue(slot, "Delivery slot");
        validateValue(idempotencyKey, "Idempotency key");

        ObjectNode body = objectMapper.createObjectNode();
        body.put("date", date);
        body.put("slot", slot.toLowerCase());

        if (note != null && !note.isBlank()) {
            body.put("note", note);
        }

        return sendRequest(
            "/v1/shipments/" + encode(awb) + "/reattempt",
            "POST", body, idempotencyKey, requestApiKey
        );
    }

    public JsonNode updateAddress(
            String awb,
            String line1,
            String landmark,
            String city,
            String pincode,
            String idempotencyKey,
            String requestApiKey) throws Exception {

        validateValue(awb, "AWB");
        validateValue(line1, "Address line");
        validateValue(landmark, "Landmark");
        validateValue(city, "City");
        validateValue(pincode, "Pincode");
        validateValue(idempotencyKey, "Idempotency key");

        if (!pincode.matches("\\d{6}")) {
            throw new IllegalArgumentException("Invalid 6-digit pincode");
        }

        ObjectNode body = objectMapper.createObjectNode();
        body.put("line1", line1);
        body.put("landmark", landmark);
        body.put("city", city);
        body.put("pincode", pincode);

        return sendRequest(
            "/v1/shipments/" + encode(awb) + "/address",
            "POST", body, idempotencyKey, requestApiKey
        );
    }

    public JsonNode convertToPrepaid(
            String awb,
            String idempotencyKey,
            String requestApiKey) throws Exception {

        validateValue(awb, "AWB");
        validateValue(idempotencyKey, "Idempotency key");

        ObjectNode body = objectMapper.createObjectNode();
        body.put("mode", "prepaid");

        return sendRequest(
            "/v1/shipments/" + encode(awb) + "/payment-mode",
            "POST", body, idempotencyKey, requestApiKey
        );
    }

    public JsonNode requestRto(
            String awb,
            String reason,
            String idempotencyKey,
            String requestApiKey) throws Exception {

        validateValue(awb, "AWB");
        validateValue(reason, "RTO reason");
        validateValue(idempotencyKey, "Idempotency key");

        ObjectNode body = objectMapper.createObjectNode();
        body.put("reason", reason);

        return sendRequest(
            "/v1/shipments/" + encode(awb) + "/rto",
            "POST", body, idempotencyKey, requestApiKey
        );
    }

    
public JsonNode optOut(
        String awb,
        String idempotencyKey,
        String requestApiKey) throws Exception {

    validateValue(awb, "AWB");
    validateValue(idempotencyKey, "Idempotency key");
    validateValue(requestApiKey, "TMS API key");

    ObjectNode body = objectMapper.createObjectNode();

    return sendRequest(
        "/v1/shipments/" + encode(awb) + "/opt-out",
        "POST", body, idempotencyKey, requestApiKey
    );
}


        // Backward-compatible methods for Day4WorkflowService

    public JsonNode reattempt(
            String awb, String date, String slot,
            String note, String idempotencyKey) throws Exception {
        return reattempt(awb, date, slot, note, idempotencyKey, apiKey);
    }

    public JsonNode updateAddress(
            String awb, String line1, String landmark,
            String city, String pincode, String idempotencyKey) throws Exception {
        return updateAddress(
            awb, line1, landmark, city, pincode, idempotencyKey, apiKey);
    }

    public JsonNode convertToPrepaid(
            String awb, String idempotencyKey) throws Exception {
        return convertToPrepaid(awb, idempotencyKey, apiKey);
    }

    public JsonNode requestRto(
            String awb, String reason, String idempotencyKey) throws Exception {
        return requestRto(awb, reason, idempotencyKey, apiKey);
    }

    public JsonNode optOut(
            String awb, String idempotencyKey) throws Exception {
        return optOut(awb, idempotencyKey, apiKey);
    }

    // At most one TMS call every 2.1 seconds, which stays under 30 per minute.
    private long nextCallAt;

    private synchronized void throttle() throws InterruptedException {
        long wait = nextCallAt - System.currentTimeMillis();
        if (wait > 0) {
            Thread.sleep(wait);
        }
        nextCallAt = System.currentTimeMillis() + RATE_LIMIT_DELAY_MS;
    }

    // Existing environment-key requests use this method.
    private JsonNode sendRequest(
            String path,
            String method,
            JsonNode body,
            String idempotencyKey) throws Exception {

        return sendRequest(
            path, method, body, idempotencyKey, apiKey
        );
    }

    // Allows evaluation requests to use their own API key.
    private JsonNode sendRequest(
            String path,
            String method,
            JsonNode body,
            String idempotencyKey,
            String requestApiKey) throws Exception {

        validateValue(requestApiKey, "TMS API key");

        String url = baseUrl + path;

        if ("POST".equals(method)) {
            validateValue(idempotencyKey, "Idempotency key");
        }

        String requestBody = body == null
                ? ""
                : objectMapper.writeValueAsString(body);

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Authorization", "Bearer " + requestApiKey)
                    .header("Accept", "application/json")
                    .timeout(requestTimeout);

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                builder.header("Idempotency-Key", idempotencyKey);
            }

            if ("POST".equals(method)) {
                builder.header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody));
            } else {
                builder.GET();
            }

            HttpResponse<String> response;

            try {
                throttle();
                response = httpClient.send(
                    builder.build(),
                    HttpResponse.BodyHandlers.ofString()
                );
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("TMS request interrupted", e);
            } catch (IOException e) {
                if (attempt == MAX_RETRIES) {
                    throw e;
                }

                TimeUnit.MILLISECONDS.sleep(attempt * 2000L);
                continue;
            }

            int status = response.statusCode();

            if (status >= 200 && status < 300) {
                if (response.body() == null || response.body().isBlank()) {
                    return objectMapper.createObjectNode();
                }

                return objectMapper.readTree(response.body());
            }

            if (status == 429 || status >= 500) {

                if (attempt == MAX_RETRIES) {
    throw new IOException(
        "TMS request failed after retries. HTTP: "
        + status
    );
}

                long delay = status == 429
                        ? getRetryAfter(response)
                        : attempt * 2000L;

                TimeUnit.MILLISECONDS.sleep(delay);
                continue;
            }

            throw new IOException("TMS API returned HTTP " + status);
        }

        throw new IOException("TMS request failed");
    }

    private long getRetryAfter(HttpResponse<String> response) {

        return response.headers()
                .firstValue("Retry-After")
                .map(value -> {
                    try {
                        return Long.parseLong(value) * 1000L;
                    } catch (NumberFormatException e) {
                        return 3000L;
                    }
                })
                .orElse(3000L);
    }

    private void validateValue(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                fieldName + " cannot be empty"
            );
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8)
                .replace("+", "%20");
    }
}
