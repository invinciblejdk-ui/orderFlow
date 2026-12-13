package com.orderflow.engine.controller;

import com.orderflow.contracts.events.InstrumentSummaryDto;
import com.orderflow.contracts.events.SymbolSnapshotResponse;
import com.orderflow.contracts.model.InstrumentKey;
import com.orderflow.engine.context.InstrumentContextManager;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orderflow")
public class OrderFlowController {

    private final InstrumentContextManager contextManager;

    public OrderFlowController(InstrumentContextManager contextManager) {
        this.contextManager = contextManager;
    }

    @GetMapping("/summary")
    public List<InstrumentSummaryDto> getAllSummaries() {
        return contextManager.getAllSummaries();
    }

    @GetMapping("/{symbol}/snapshot")
    public SymbolSnapshotResponse getSnapshot(@PathVariable String symbol) {
        InstrumentKey key = InstrumentKey.valueOf(symbol.toUpperCase());
        return contextManager.getSnapshot(key);
    }
}
