
package com.nirmala.deliveryndrrescue.tms;

import org.springframework.beans.factory.annotation.Autowired;
import java.net.http.HttpTimeoutException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.requestTimeout = requestTimeout;

        if (baseUrl == null || apiKey == null) {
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
            String url = baseUrl + "/v1/ndr"
                    + "?status=open"
                    + "&page=" + page
                    + "&per_page=" + PER_PAGE;

            System.out.println("Requesting NDR page: " + page);

            JsonNode response = sendRequest(url);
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
                    "Fetched page " + page
                    + " | Records: " + records.size()
                    + " | Total fetched: " + allRecords.size()
            );

            if (nextPage != null) {
                TimeUnit.MILLISECONDS.sleep(RATE_LIMIT_DELAY_MS);
            }

            page = nextPage == null ? 0 : nextPage;

        } while (page != 0);

        System.out.println(
            "Total NDR records fetched: " + allRecords.size()
        );

        return allRecords;
    }

    public JsonNode getShipmentDetails(String awb) throws Exception {

        if (awb == null || awb.isBlank()) {
            throw new IllegalArgumentException("AWB cannot be empty");
        }

        String url = baseUrl + "/v1/shipments/" + awb;

        return sendRequest(url);
    }

    private JsonNode sendRequest(String url) throws Exception {

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Accept", "application/json")
                    .timeout(requestTimeout)
                    .GET()
                    .build();

            HttpResponse<String> response;

            try {
                response = httpClient.send(
                        request,
                        HttpResponse.BodyHandlers.ofString()
                );

            } catch (HttpTimeoutException e) {

                System.out.println(
                    "TMS request timed out on attempt " + attempt
                );

                if (attempt == MAX_RETRIES) {
                    throw new IOException(
                        "TMS request timed out after all retries", e
                    );
                }

                System.out.println(
                    "TMS request timed out. Retrying attempt "
                    + (attempt + 1)
                );

                TimeUnit.MILLISECONDS.sleep(attempt * 2000L);
                continue;
            }

            int status = response.statusCode();

            System.out.println("TMS HTTP Status: " + status);

            if (status >= 200 && status < 300) {
                return objectMapper.readTree(response.body());
            }

            if (status >= 400) {
                System.out.println(
                    "TMS Error Response: " + response.body()
                );
            }

            if (status == 429 || status >= 500) {

                if (attempt == MAX_RETRIES) {
                    throw new IOException(
                        "TMS request failed after retries. HTTP: " + status
                    );
                }

                long delay = status == 429
                        ? getRetryAfter(response)
                        : attempt * 2000L;

                System.out.println(
                    "Temporary TMS error: " + status
                    + ". Retrying..."
                );

                TimeUnit.MILLISECONDS.sleep(delay);
                continue;
            }

            throw new IOException(
                "TMS API returned HTTP " + status
            );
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
}
