package com.cargologistics;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

final class RoutePlanner {
    record FlightOption(String flightNumber, String departure, String arrival,
                        BigDecimal capacity, BigDecimal currentWeight, String status,
                        BigDecimal pricePerKg) {}

    private record AirportCost(String airport, BigDecimal cost) {}

    private RoutePlanner() {}

    static List<FlightOption> findRoute(List<FlightOption> flights, String source, String destination,
                                        BigDecimal weight, Map<String, Set<String>> prohibitedItems,
                                        String category) {
        List<FlightOption> available = flights.stream()
                .filter(flight -> "Loading".equals(flight.status()))
                .filter(flight -> flight.capacity().subtract(flight.currentWeight()).compareTo(weight) >= 0)
                .filter(flight -> !prohibitedItems.getOrDefault(flight.arrival(), Set.of()).contains(category))
                .toList();

        List<FlightOption> direct = available.stream()
                .filter(flight -> flight.departure().equals(source) && flight.arrival().equals(destination))
                .min(Comparator.comparing(FlightOption::pricePerKg))
                .map(List::of)
                .orElse(null);
        if (direct != null) {
            return direct;
        }

        Map<String, BigDecimal> bestCost = new HashMap<>();
        Map<String, FlightOption> previousFlight = new HashMap<>();
        PriorityQueue<AirportCost> queue = new PriorityQueue<>(Comparator.comparing(AirportCost::cost));
        bestCost.put(source, BigDecimal.ZERO);
        queue.add(new AirportCost(source, BigDecimal.ZERO));

        while (!queue.isEmpty()) {
            AirportCost current = queue.poll();
            if (current.cost().compareTo(bestCost.getOrDefault(current.airport(), BigDecimal.valueOf(Double.MAX_VALUE))) > 0) {
                continue;
            }
            if (current.airport().equals(destination)) {
                break;
            }
            for (FlightOption flight : available) {
                if (!flight.departure().equals(current.airport())) {
                    continue;
                }
                BigDecimal candidate = current.cost().add(flight.pricePerKg());
                if (candidate.compareTo(bestCost.getOrDefault(flight.arrival(), BigDecimal.valueOf(Double.MAX_VALUE))) < 0) {
                    bestCost.put(flight.arrival(), candidate);
                    previousFlight.put(flight.arrival(), flight);
                    queue.add(new AirportCost(flight.arrival(), candidate));
                }
            }
        }

        if (!bestCost.containsKey(destination)) {
            return null;
        }

        List<FlightOption> route = new ArrayList<>();
        String airport = destination;
        while (!airport.equals(source)) {
            FlightOption flight = previousFlight.get(airport);
            if (flight == null) {
                return null;
            }
            route.add(0, flight);
            airport = flight.departure();
        }
        return route;
    }
}
