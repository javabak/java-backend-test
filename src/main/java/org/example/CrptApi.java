package org.example;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class CrptApi {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final RateLimiter rateLimiter;
    private final String apiUrl = "https://ismp.crpt.ru/api/v3/lk/documents/create";


    public CrptApi(TimeUnit timeUnit, int requestLimit) {
        if (requestLimit <= 0) {
            throw new IllegalArgumentException("Limit must be positive");
        }
        this.httpClient = HttpClient.newHttpClient();
        this.objectMapper = new ObjectMapper();
        this.rateLimiter = new RateLimiter(timeUnit, requestLimit);
    }

    /**
     * Создание документа для ввода в оборот товара, произведенного в РФ.
     */
    public void createDocument(Document document, String signature) throws IOException, InterruptedException {
        rateLimiter.acquire();

        String requestBody = objectMapper.writeValueAsString(document);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .header("Content-Type", "application/json")
                .header("Signature", signature)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            // В реальной системе здесь должна быть логика обработки ошибок API
            System.err.println("Error from API: " + response.statusCode() + " - " + response.body());
        }
    }

    /**
     * Внутренний класс для ограничения частоты запросов.
     */
    private static class RateLimiter {
        private final int limit;
        private int currentRequests = 0;
        private final ScheduledExecutorService scheduler;

        public RateLimiter(TimeUnit timeUnit, int limit) {
            this.limit = limit;
            this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread t = new Thread(runnable);
                t.setDaemon(true); // Чтобы не мешать завершению приложения
                return t;
            });

            // Сброс счетчика через равные промежутки времени
            this.scheduler.scheduleAtFixedRate(() -> {
                synchronized (this) {
                    currentRequests = 0;
                    this.notifyAll();
                }
            }, 0, 1, timeUnit);
        }

        public synchronized void acquire() throws InterruptedException {
            while (currentRequests >= limit) {
                this.wait();
            }
            currentRequests++;
        }
    }

    public static class Document {
        @JsonProperty("description")
        public Description description;
        @JsonProperty("doc_id")
        public String docId;
        @JsonProperty("doc_status")
        public String docStatus;
        @JsonProperty("doc_type")
        public String docType = "LP_INTRODUCE_GOODS";
        @JsonProperty("importRequest")
        public boolean importRequest;
        @JsonProperty("owner_inn")
        public String ownerInn;
        @JsonProperty("participant_inn")
        public String participantInn;
        @JsonProperty("producer_inn")
        public String producerInn;
        @JsonProperty("production_date")
        public String productionDate;
        @JsonProperty("production_type")
        public String productionType;
        @JsonProperty("products")
        public List<Product> products;
        @JsonProperty("reg_date")
        public String regDate;
        @JsonProperty("reg_number")
        public String regNumber;

        public static class Description {
            public String participantInn;
        }

        public static class Product {
            @JsonProperty("certificate_document")
            public String certificateDocument;
            @JsonProperty("certificate_document_date")
            public String certificateDocumentDate;
            @JsonProperty("certificate_document_number")
            public String certificateDocumentNumber;
            @JsonProperty("owner_inn")
            public String ownerInn;
            @JsonProperty("producer_inn")
            public String producerInn;
            @JsonProperty("production_date")
            public String productionDate;
            @JsonProperty("tnved_code")
            public String tnvedCode;
            @JsonProperty("uit_code")
            public String uitCode;
            @JsonProperty("uitu_code")
            public String uituCode;
        }
    }
}
