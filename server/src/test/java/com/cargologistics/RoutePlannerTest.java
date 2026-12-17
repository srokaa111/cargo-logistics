package com.cargologistics;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RoutePlannerTest {
    @Test
    void choosesCheapestAvailableMultiLegRoute() {
        List<RoutePlanner.FlightOption> flights = List.of(
                flight("BC", "B", "C", "2", "0"),
                flight("CD", "C", "D", "2", "0"),
                flight("BA", "B", "A", "1", "0"),
                flight("AD", "A", "D", "10", "0"));

        List<RoutePlanner.FlightOption> route = RoutePlanner.findRoute(
                flights, "B", "D", decimal("1"), Map.of(), "books");

        assertEquals(List.of("BC", "CD"), route.stream().map(RoutePlanner.FlightOption::flightNumber).toList());
    }

    @Test
    void rejectsRoutesWithInsufficientCapacityOrRestrictedArrival() {
        List<RoutePlanner.FlightOption> flights = List.of(
            new RoutePlanner.FlightOption("BC", "B", "C", decimal("10"), decimal("9"), "Loading", decimal("1")),
                flight("CD", "C", "D", "1", "0"),
                flight("BX", "B", "X", "1", "0"),
                flight("XD", "X", "D", "1", "0"));

        List<RoutePlanner.FlightOption> route = RoutePlanner.findRoute(
                flights, "B", "D", decimal("2"), Map.of("X", Set.of("books")), "books");

        assertNull(route);
    }

    private static RoutePlanner.FlightOption flight(String number, String from, String to, String price, String currentWeight) {
        return new RoutePlanner.FlightOption(number, from, to, decimal("20"), decimal(currentWeight),
                "Loading", decimal(price));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
