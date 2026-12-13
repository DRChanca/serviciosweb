package com.example.clinica.repository;

import com.example.clinica.model.EstadoTratamiento;
import com.example.clinica.model.Tratamiento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TratamientoRepository extends JpaRepository<Tratamiento, Long> {

    List<Tratamiento> findByPacienteId(Long pacienteId);

    List<Tratamiento> findByProfesionalId(Long profesionalId);

    List<Tratamiento> findByPacienteIdAndEstado(Long pacienteId, EstadoTratamiento estado);

    List<Tratamiento> findByEstado(EstadoTratamiento estado);
}
