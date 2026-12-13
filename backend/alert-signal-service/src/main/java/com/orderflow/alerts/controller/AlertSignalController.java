package com.orderflow.alerts.controller;

import com.orderflow.alerts.service.AlertStorageService;
import com.orderflow.contracts.events.AlertEvent;
import com.orderflow.contracts.model.InstrumentKey;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
public class AlertSignalController {

    private final AlertStorageService storageService;

    public AlertSignalController(AlertStorageService storageService) {
        this.storageService = storageService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void ingestAlert(@RequestBody AlertEvent event) {
        storageService.record(event);
    }

    @GetMapping
    public List<AlertEvent> listAlerts(
            @RequestParam(required = false) String symbol,
            @RequestParam(defaultValue = "100") int limit) {
        InstrumentKey key = (symbol != null && !symbol.isBlank())
                ? InstrumentKey.valueOf(symbol.toUpperCase())
                : null;
        return storageService.list(key, limit);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearAlerts() {
        storageService.clear();
    }
}
