package com.example.clinica.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/** Médico de la clínica: profesional con número de registro único. Puede tener hasta {@value #MAX_COCHES} coches. */
@Entity
@Table(name = "medicos")
public class Medico extends Profesional {

    public static final int MAX_COCHES = 2;

    @Column(name = "numero_registro", nullable = false, unique = true, length = 100)
    private String numeroRegistro;

    public Medico() {
    }

    public Medico(String nombre, Usuario usuario, String numeroRegistro) {
        super(nombre, usuario);
        this.numeroRegistro = numeroRegistro;
    }

    @PrePersist
    @PreUpdate
    void validateMedico() {
        this.numeroRegistro = DomainValidation.requireText(this.numeroRegistro, "número de registro");
    }

    @Override
    public int getMaxCoches() {
        return MAX_COCHES;
    }

    public String getNumeroRegistro() { return numeroRegistro; }
    public void setNumeroRegistro(String numeroRegistro) { this.numeroRegistro = numeroRegistro; }

    @Override
    public String toString() {
        return "Medico{id=" + getId() + ", nombre='" + getNombre() + "', numeroRegistro='" + numeroRegistro + "'}";
    }
}
