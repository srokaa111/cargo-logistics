package com.cargologistics;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CargoController {
    private final CargoService cargoService;

    public CargoController(CargoService cargoService) {
        this.cargoService = cargoService;
    }

    @GetMapping("/data/all")
    public Map<String, Object> getAllData() {
        return cargoService.getAllData();
    }

    @GetMapping("/data/airports")
    public List<Map<String, Object>> getAirports() {
        return cargoService.getAirports();
    }

    @GetMapping("/data/flights")
    public List<Map<String, Object>> getFlights() {
        return cargoService.getFlights();
    }

    @GetMapping("/data/packages")
    public List<Map<String, Object>> getPackages() {
        return cargoService.getPackages(null, null, null);
    }

    @GetMapping("/packages/search")
    public List<Map<String, Object>> searchPackages(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) BigDecimal minWeight) {
        return cargoService.getPackages(id, status, minWeight);
    }

    @PostMapping("/packages/register")
    public ResponseEntity<String> registerPackage(@RequestBody RegistrationRequest request, HttpServletRequest servletRequest) {
        String trackingNumber = cargoService.registerPackage(request.cargoData(), servletRequest.getRemoteAddr());
        return ResponseEntity.ok("Package sent successfully. You can track it by its tracking code: " + trackingNumber);
    }

    @PatchMapping("/flights/{flightId}/depart")
    public ResponseEntity<String> departFlight(@PathVariable String flightId) {
        cargoService.departFlight(flightId);
        return ResponseEntity.ok("Flight departed successfully.");
    }

    public record RegistrationRequest(CargoService.CargoRequest cargoData) {}
}
