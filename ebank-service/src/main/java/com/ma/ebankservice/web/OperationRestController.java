package com.ma.ebankservice.web;

import com.ma.ebankservice.entities.Operation;
import com.ma.ebankservice.service.OperationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class OperationRestController {

    public record OperationRequest(String type, double amount) {}

    private final OperationService service;

    public OperationRestController(OperationService service) {
        this.service = service;
    }

    @PostMapping("/accounts/{id}/operations")
    public Operation add(@PathVariable String id, @RequestBody OperationRequest req) {
        return service.record(id, req.type(), req.amount());
    }

    @GetMapping("/accounts/{id}/operations")
    public List<Operation> list(@PathVariable String id) {
        return service.byAccount(id);
    }

    @PostMapping("/operations/demo")
    public Map<String, Object> demo(@RequestParam("mois") String mois) {
        return Map.of("generated", service.demo(mois));
    }

    @PostMapping("/operations/simulate")
    public Map<String, Object> simulate(@RequestParam(defaultValue = "20") int count) {
        return Map.of("generated", service.simulate(Math.min(count, 500)));
    }
}