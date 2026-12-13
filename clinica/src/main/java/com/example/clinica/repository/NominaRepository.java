package com.example.clinica.repository;

import com.example.clinica.model.Nomina;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NominaRepository extends JpaRepository<Nomina, Long> {

    List<Nomina> findByProfesionalId(Long profesionalId);
}
