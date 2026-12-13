package com.example.garaje.repository;

import com.example.garaje.model.Estancia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EstanciaRepository extends JpaRepository<Estancia, Long> {


    List<Estancia> findByHoraSalidaIsNullOrderByHoraLlegadaAsc();

    Optional<Estancia> findByMatriculaIgnoreCaseAndHoraSalidaIsNull(String matricula);

    boolean existsByMatriculaIgnoreCaseAndHoraSalidaIsNull(String matricula);

    long countByHoraSalidaIsNull();

    List<Estancia> findByHoraSalidaIsNotNullOrderByHoraLlegadaDesc();

    List<Estancia> findByMatriculaIgnoreCaseOrderByHoraLlegadaDesc(String matricula);

    List<Estancia> findByHoraLlegadaBetweenOrderByHoraLlegadaAsc(LocalDateTime desde, LocalDateTime hasta);

    List<Estancia> findByMatriculaInAndHoraSalidaIsNullOrderByHoraLlegadaAsc(Collection<String> matriculas);

    List<Estancia> findByMatriculaInOrderByHoraLlegadaDesc(Collection<String> matriculas);
}
