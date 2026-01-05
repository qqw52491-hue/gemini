package com.medical.backend.controller;

import com.medical.backend.entity.Appointment;
import com.medical.backend.service.AppointmentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
@RequestMapping("/api/appointments")
@CrossOrigin(origins = "*") // Allow frontend requests
public class AppointmentController {

    @Autowired
    private AppointmentService appointmentService;

    @GetMapping
    public Flux<Appointment> getAppointments() {
        return appointmentService.getAllAppointments();
    }

    @PostMapping
    public Mono<Appointment> createAppointment(@RequestBody Appointment appointment) {
        // Simple default status if missing
        if (appointment.getStatus() == null) {
            appointment.setStatus("待支付");
        }
        return appointmentService.createAppointment(appointment);
    }

    @PutMapping("/{id}/status")
    public Mono<Void> updateStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String status = body.get("status");
        if (status != null) {
            return appointmentService.updateStatus(id, status);
        }
        return Mono.empty();
    }
}
