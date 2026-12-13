package com.example.clinica.repository;

import com.example.clinica.model.Cita;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface CitaRepository extends JpaRepository<Cita, Long> {

    List<Cita> findByPacienteIdOrderByFechaAsc(Long pacienteId);

    List<Cita> findByProfesionalIdOrderByFechaAsc(Long profesionalId);

    List<Cita> findByProfesionalIdAndFechaBetweenOrderByFechaAsc(Long profesionalId,
                                                                 LocalDateTime desde,
                                                                 LocalDateTime hasta);
}
