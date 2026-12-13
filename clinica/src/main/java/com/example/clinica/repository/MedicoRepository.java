package com.example.clinica.repository;

import com.example.clinica.model.Medico;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MedicoRepository extends JpaRepository<Medico, Long> {

    Optional<Medico> findByUsuarioId(Long usuarioId);

    Optional<Medico> findByNumeroRegistro(String numeroRegistro);

    boolean existsByNumeroRegistro(String numeroRegistro);

    List<Medico> findByNombreContainingIgnoreCase(String nombre);
}
