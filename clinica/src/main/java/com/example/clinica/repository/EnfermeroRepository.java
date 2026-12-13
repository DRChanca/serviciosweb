package com.example.clinica.repository;

import com.example.clinica.model.Enfermero;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnfermeroRepository extends JpaRepository<Enfermero, Long> {

    Optional<Enfermero> findByUsuarioId(Long usuarioId);

    List<Enfermero> findByNombreContainingIgnoreCase(String nombre);
}
