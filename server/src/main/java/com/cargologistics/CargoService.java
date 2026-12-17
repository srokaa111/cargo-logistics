package com.cargologistics;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CargoService {
    private static final BigDecimal DANGEROUS_CARGO_SURCHARGE = new BigDecimal("0.5");
    private final JdbcTemplate jdbc;
    private final SecurityAuditService securityAudit;

    public CargoService(JdbcTemplate jdbc, SecurityAuditService securityAudit) {
        this.jdbc = jdbc;
        this.securityAudit = securityAudit;
    }

    public Map<String, Object> getAllData() {
        return Map.of("airports_and_zones", getAirports(), "active_flights", getFlights(), "packages", getPackages(null, null, null));
    }

    public List<Map<String, Object>> getAirports() {
        List<Map<String, Object>> airports = jdbc.query("SELECT code, country, airport_type FROM airport ORDER BY code", (rs, row) -> {
            Map<String, Object> airport = new HashMap<>();
            airport.put("code", rs.getString("code"));
            airport.put("country", rs.getString("country"));
            airport.put("type", rs.getString("airport_type"));
            airport.put("prohibited_items", new ArrayList<String>());
            return airport;
        });
        Map<String, Map<String, Object>> byCode = airports.stream()
                .collect(Collectors.toMap(airport -> (String) airport.get("code"), airport -> airport));
        jdbc.query("SELECT airport_code, item FROM airport_prohibition ORDER BY item", rs -> {
            @SuppressWarnings("unchecked")
            List<String> prohibited = (List<String>) byCode.get(rs.getString("airport_code")).get("prohibited_items");
            prohibited.add(rs.getString("item"));
        });
        return airports;
    }

    public List<Map<String, Object>> getFlights() {
        return jdbc.query("""
                SELECT flight_number, departure_code, arrival_code, max_weight_capacity,
                       current_weight, status, price_per_kg
                FROM flight ORDER BY flight_number
                """, (rs, row) -> {
            Map<String, Object> flight = new HashMap<>();
            flight.put("flightNumber", rs.getString("flight_number"));
            flight.put("departure", rs.getString("departure_code"));
            flight.put("arrival", rs.getString("arrival_code"));
            flight.put("maxWeightCapacity", rs.getBigDecimal("max_weight_capacity"));
            flight.put("currentWeight", rs.getBigDecimal("current_weight"));
            flight.put("status", rs.getString("status"));
            flight.put("pricePerKg", rs.getBigDecimal("price_per_kg"));
            return flight;
        });
    }

    public List<Map<String, Object>> getPackages(String trackingId, String status, BigDecimal minimumWeight) {
        StringBuilder sql = new StringBuilder("""
                SELECT s.tracking_number, s.label, s.source_code, s.destination_code, s.weight,
                       s.category, s.dangerous, s.price,
                       CASE WHEN EXISTS (
                           SELECT 1 FROM shipment_flight sf JOIN flight f USING (flight_number)
                           WHERE sf.tracking_number = s.tracking_number AND f.status = 'In transit'
                       ) THEN 'In transit' ELSE 'Loading' END AS shipment_status
                FROM shipment s WHERE 1 = 1
                """);
        List<Object> parameters = new ArrayList<>();
        if (trackingId != null && !trackingId.isBlank()) {
            sql.append(" AND LOWER(s.tracking_number) LIKE ?");
            parameters.add("%" + trackingId.toLowerCase() + "%");
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND (CASE WHEN EXISTS (SELECT 1 FROM shipment_flight sf JOIN flight f USING (flight_number) WHERE sf.tracking_number = s.tracking_number AND f.status = 'In transit') THEN 'In transit' ELSE 'Loading' END) = ?");
            parameters.add(status);
        }
        if (minimumWeight != null) {
            sql.append(" AND s.weight >= ?");
            parameters.add(minimumWeight);
        }
        sql.append(" ORDER BY s.tracking_number");

        return jdbc.query(sql.toString(), (rs, row) -> {
            String trackingNumber = rs.getString("tracking_number");
            Map<String, Object> shipment = new HashMap<>();
            shipment.put("trackingNumber", trackingNumber);
            shipment.put("label", rs.getString("label"));
            shipment.put("source", rs.getString("source_code"));
            shipment.put("destination", rs.getString("destination_code"));
            shipment.put("weight", rs.getBigDecimal("weight"));
            shipment.put("category", rs.getString("category"));
            shipment.put("dangerous", rs.getBoolean("dangerous"));
            shipment.put("price", rs.getBigDecimal("price"));
            shipment.put("status", rs.getString("shipment_status"));
            shipment.put("flights", jdbc.queryForList("SELECT flight_number FROM shipment_flight WHERE tracking_number = ? ORDER BY route_order", String.class, trackingNumber));
            return shipment;
        }, parameters.toArray());
    }

    @Transactional
    public String registerPackage(CargoRequest request, String clientIp) {
        if (request.label() == null || request.label().isBlank() || request.source() == null
                || request.destination() == null || request.category() == null || request.category().isBlank()
                || request.weight() == null || request.weight().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Complete all fields and enter a positive package weight.");
        }
        if (request.source().equalsIgnoreCase(request.destination())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source and destination must be different airports.");
        }
        String source = request.source().trim().toUpperCase();
        String destination = request.destination().trim().toUpperCase();
        String category = request.category().trim();
        if (!airportExists(source) || !airportExists(destination)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose valid airport codes.");
        }

        Map<String, Set<String>> restrictions = jdbc.query("SELECT airport_code, item FROM airport_prohibition", rs -> {
            Map<String, Set<String>> result = new HashMap<>();
            while (rs.next()) {
                String code = rs.getString("airport_code");
                result.computeIfAbsent(code, ignored -> new java.util.HashSet<>()).add(rs.getString("item"));
            }
            return result;
        });
        if (restrictions.getOrDefault(source, Set.of()).contains(category)
                || restrictions.getOrDefault(destination, Set.of()).contains(category)) {
            securityAudit.record(clientIp, source, destination, category);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Security breach: prohibited cargo cannot be sent. This attempt has been logged.");
        }

        List<RoutePlanner.FlightOption> availableFlights = jdbc.query("""
                SELECT flight_number, departure_code, arrival_code, max_weight_capacity,
                       current_weight, status, price_per_kg
                FROM flight WHERE status = 'Loading' FOR UPDATE
                """, (rs, row) -> new RoutePlanner.FlightOption(
                rs.getString("flight_number"), rs.getString("departure_code"), rs.getString("arrival_code"),
                rs.getBigDecimal("max_weight_capacity"), rs.getBigDecimal("current_weight"),
                rs.getString("status"), rs.getBigDecimal("price_per_kg")));

        List<RoutePlanner.FlightOption> route = RoutePlanner.findRoute(
                availableFlights, source, destination, request.weight(), restrictions, category);
        if (route == null || route.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Package could not be sent. No valid flights are currently available.");
        }

        BigDecimal price = route.stream()
                .map(flight -> flight.pricePerKg().multiply(request.weight()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (Boolean.TRUE.equals(request.dangerous())) {
            price = price.multiply(BigDecimal.ONE.add(DANGEROUS_CARGO_SURCHARGE));
        }
        price = price.setScale(2, RoundingMode.HALF_UP);

        Integer nextNumber = jdbc.queryForObject(
                "SELECT COALESCE(MAX(CAST(SUBSTRING(tracking_number FROM 5) AS INTEGER)), 0) + 1 FROM shipment",
                Integer.class);
        String trackingNumber = "TRK-%04d".formatted(nextNumber);
        jdbc.update("""
                INSERT INTO shipment(tracking_number, label, source_code, destination_code, weight, category, dangerous, price)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, trackingNumber, request.label().trim(), source, destination, request.weight(), category,
                Boolean.TRUE.equals(request.dangerous()), price);

        int routeOrder = 0;
        for (RoutePlanner.FlightOption flight : route) {
            int updated = jdbc.update("UPDATE flight SET current_weight = current_weight + ? WHERE flight_number = ? AND status = 'Loading' AND max_weight_capacity - current_weight >= ?",
                    request.weight(), flight.flightNumber(), request.weight());
            if (updated != 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Flight capacity changed. Please try again.");
            }
            jdbc.update("INSERT INTO shipment_flight(tracking_number, flight_number, route_order) VALUES (?, ?, ?)",
                    trackingNumber, flight.flightNumber(), routeOrder++);
        }
        return trackingNumber;
    }

    @Transactional
    public void departFlight(String flightNumber) {
        int updated = jdbc.update("UPDATE flight SET status = 'In transit' WHERE flight_number = ? AND status = 'Loading'", flightNumber);
        if (updated == 0) {
            Integer exists = jdbc.queryForObject("SELECT COUNT(*) FROM flight WHERE flight_number = ?", Integer.class, flightNumber);
            if (exists == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Flight not found.");
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Flight is already in transit.");
        }
    }

    private boolean airportExists(String code) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM airport WHERE code = ?", Integer.class, code) > 0;
    }

    public record CargoRequest(String label, String source, String destination, BigDecimal weight,
                               String category, Boolean dangerous) {}
}
