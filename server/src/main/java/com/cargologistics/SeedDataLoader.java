package com.cargologistics;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;

@Component
public class SeedDataLoader implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public SeedDataLoader(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM airport", Integer.class) > 0) {
            return;
        }

        try (InputStream input = new ClassPathResource("seed-data.json").getInputStream()) {
            JsonNode root = objectMapper.readTree(input);
            for (JsonNode airport : root.path("airports_and_zones")) {
                String code = airport.path("code").asText();
                jdbc.update("INSERT INTO airport(code, country, airport_type) VALUES (?, ?, ?)",
                        code, airport.path("country").asText(), airport.path("type").asText());
                for (JsonNode item : airport.path("prohibited_items")) {
                    jdbc.update("INSERT INTO airport_prohibition(airport_code, item) VALUES (?, ?)",
                            code, item.asText());
                }
            }

            for (JsonNode flight : root.path("active_flights")) {
                jdbc.update("""
                        INSERT INTO flight(flight_number, departure_code, arrival_code, max_weight_capacity,
                                           current_weight, status, price_per_kg)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """, flight.path("flightNumber").asText(), flight.path("departure").asText(),
                        flight.path("arrival").asText(), flight.path("maxWeightCapacity").decimalValue(),
                        flight.path("currentWeight").decimalValue(), flight.path("status").asText(),
                        flight.path("pricePerKg").decimalValue());
            }

            for (JsonNode shipment : root.path("packages")) {
                String trackingNumber = shipment.path("trackingNumber").asText();
                jdbc.update("""
                        INSERT INTO shipment(tracking_number, label, source_code, destination_code, weight,
                                             category, dangerous, price)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """, trackingNumber,
                        shipment.path("label").isMissingNode() ? null : shipment.path("label").asText(),
                        shipment.path("source").asText(), shipment.path("destination").asText(),
                        shipment.path("weight").decimalValue(), shipment.path("category").asText(),
                        shipment.path("dangerous").asBoolean(false), shipment.path("price").decimalValue());
                int routeOrder = 0;
                for (JsonNode flightNumber : shipment.path("flights")) {
                    jdbc.update("INSERT INTO shipment_flight(tracking_number, flight_number, route_order) VALUES (?, ?, ?)",
                            trackingNumber, flightNumber.asText(), routeOrder++);
                }
            }
        }
    }
}
