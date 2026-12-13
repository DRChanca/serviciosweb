package com.example.clinica.service;

import com.example.clinica.exception.ResourceNotFoundException;
import com.example.clinica.model.Nomina;
import com.example.clinica.model.Profesional;
import com.example.clinica.repository.NominaRepository;
import com.example.clinica.repository.ProfesionalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class NominaService {

    private final NominaRepository nominaRepository;
    private final ProfesionalRepository profesionalRepository;

    public NominaService(NominaRepository nominaRepository, ProfesionalRepository profesionalRepository) {
        this.nominaRepository = nominaRepository;
        this.profesionalRepository = profesionalRepository;
    }

    @Transactional
    public Nomina create(BigDecimal dineroAlMes, Long profesionalId) {
        requireDineroAlMes(dineroAlMes);
        requireProfesionalId(profesionalId);
        Profesional profesional = loadProfesional(profesionalId);
        return nominaRepository.saveAndFlush(new Nomina(dineroAlMes, profesional));
    }

    public Nomina findById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("El id de la nómina es obligatorio");
        }
        return nominaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No existe la nómina con id " + id));
    }

    public List<Nomina> findAll() {
        return nominaRepository.findAll();
    }

    public List<Nomina> findByProfesionalId(Long profesionalId) {
        requireProfesionalId(profesionalId);
        return nominaRepository.findByProfesionalId(profesionalId);
    }

    @Transactional
    public Nomina update(Long id, BigDecimal dineroAlMes, Long profesionalId) {
        Nomina existente = findById(id);
        requireDineroAlMes(dineroAlMes);
        requireProfesionalId(profesionalId);
        Profesional profesional = loadProfesional(profesionalId);
        existente.setDineroAlMes(dineroAlMes);
        existente.setProfesional(profesional);
        return nominaRepository.saveAndFlush(existente);
    }

    @Transactional
    public void delete(Long id) {
        Nomina existente = findById(id);
        nominaRepository.delete(existente);
        nominaRepository.flush();
    }

    private Profesional loadProfesional(Long profesionalId) {
        return profesionalRepository.findById(profesionalId)
                .orElseThrow(() -> new ResourceNotFoundException("No existe el profesional con id " + profesionalId));
    }

    static void requireDineroAlMes(BigDecimal dineroAlMes) {
        if (dineroAlMes == null) {
            throw new IllegalArgumentException("El dinero al mes es obligatorio");
        }
        if (dineroAlMes.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El dinero al mes no puede ser negativo");
        }
    }

    static void requireProfesionalId(Long profesionalId) {
        if (profesionalId == null) {
            throw new IllegalArgumentException("El profesionalId es obligatorio");
        }
    }
}
