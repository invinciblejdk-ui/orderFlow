package com.orderflow.configservice.controller;

import com.orderflow.configservice.service.ConfigRegistryService;
import com.orderflow.contracts.model.EngineConfigDto;
import com.orderflow.contracts.model.InstrumentMetaDto;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ConfigInstrumentController {

    private final ConfigRegistryService registryService;

    public ConfigInstrumentController(ConfigRegistryService registryService) {
        this.registryService = registryService;
    }

    @GetMapping("/instruments")
    public List<InstrumentMetaDto> listInstruments() {
        return registryService.getAllInstruments();
    }

    @GetMapping("/config")
    public EngineConfigDto getConfig() {
        return registryService.getConfig();
    }

    @PutMapping("/config")
    public EngineConfigDto updateConfig(@RequestBody EngineConfigDto patch) {
        return registryService.updateConfig(patch);
    }
}
