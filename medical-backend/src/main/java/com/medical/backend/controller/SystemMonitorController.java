package com.medical.backend.controller;

import com.medical.backend.model.SystemStatus;
import com.medical.backend.service.SystemMonitorService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/monitor")
public class SystemMonitorController {

    private final SystemMonitorService monitorService;

    public SystemMonitorController(SystemMonitorService monitorService) {
        this.monitorService = monitorService;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<SystemStatus> streamSystemStatus() {
        return monitorService.getSystemStatusStream();
    }
}
