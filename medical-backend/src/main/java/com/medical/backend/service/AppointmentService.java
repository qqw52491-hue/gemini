package com.medical.backend.service;

import com.medical.backend.entity.Appointment;
import com.medical.backend.mapper.AppointmentMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.concurrent.Executors;

@Service
public class AppointmentService {

    @Autowired
    private AppointmentMapper appointmentMapper;

    // Use a Virtual Thread Executor for blocking DB calls
    private final reactor.core.scheduler.Scheduler virtualThreadScheduler = Schedulers
            .fromExecutor(Executors.newVirtualThreadPerTaskExecutor());

    public Flux<Appointment> getAllAppointments() {
        return Mono.fromCallable(() -> appointmentMapper.findAll())
                .subscribeOn(virtualThreadScheduler)
                .flatMapMany(Flux::fromIterable);
    }

    public Mono<Appointment> createAppointment(Appointment appointment) {
        return Mono.fromCallable(() -> {
            appointmentMapper.insert(appointment);
            return appointment;
        }).subscribeOn(virtualThreadScheduler);
    }

    public Mono<Void> updateStatus(Long id, String status) {
        return Mono.fromCallable(() -> {
            appointmentMapper.updateStatus(id, status);
            return null;
        }).subscribeOn(virtualThreadScheduler).then();
    }
}
