package com.medical.backend.mapper;

import com.medical.backend.entity.Appointment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface AppointmentMapper {
    List<Appointment> findAll();

    Appointment findById(Long id);

    void insert(Appointment appointment);

    void updateStatus(@Param("id") Long id, @Param("status") String status);
}
