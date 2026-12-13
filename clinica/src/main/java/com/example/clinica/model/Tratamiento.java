package com.example.clinica.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/** Tratamiento que un profesional aplica a un paciente. */
@Entity
@Table(name = "tratamientos", indexes = {
        @Index(name = "idx_tratamientos_paciente", columnList = "paciente_id"),
        @Index(name = "idx_tratamientos_profesional", columnList = "profesional_id"),
        @Index(name = "idx_tratamientos_estado", columnList = "estado")
})
public class Tratamiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profesional_id", nullable = false)
    private Profesional profesional;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoTratamiento estado = EstadoTratamiento.EN_CURSO;

    public Tratamiento() {
    }

    public Tratamiento(String nombre, Profesional profesional, Paciente paciente) {
        this.nombre = nombre;
        this.profesional = profesional;
        this.paciente = paciente;
    }

    @PrePersist
    @PreUpdate
    void validate() {
        this.nombre = DomainValidation.requireText(this.nombre, "nombre del tratamiento");
        if (this.estado == null) {
            this.estado = EstadoTratamiento.EN_CURSO;
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Profesional getProfesional() { return profesional; }
    public void setProfesional(Profesional profesional) { this.profesional = profesional; }
    public Paciente getPaciente() { return paciente; }
    public void setPaciente(Paciente paciente) { this.paciente = paciente; }
    public EstadoTratamiento getEstado() { return estado; }
    public void setEstado(EstadoTratamiento estado) { this.estado = estado; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof Tratamiento other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Tratamiento.class.hashCode();
    }

    @Override
    public String toString() {
        return "Tratamiento{id=" + id + ", nombre='" + nombre + "', estado=" + estado + "}";
    }
}
