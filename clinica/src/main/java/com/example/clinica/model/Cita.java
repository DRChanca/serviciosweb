package com.example.clinica.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Cita entre un profesional y un paciente en una fecha/hora concreta. */
@Entity
@Table(name = "citas", indexes = {
        @Index(name = "idx_citas_profesional_fecha", columnList = "profesional_id, fecha"),
        @Index(name = "idx_citas_paciente_fecha", columnList = "paciente_id, fecha")
})
public class Cita {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profesional_id", nullable = false)
    private Profesional profesional;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @Column(nullable = false)
    private LocalDateTime fecha;

    public Cita() {
    }

    public Cita(Profesional profesional, Paciente paciente, LocalDateTime fecha) {
        this.profesional = profesional;
        this.paciente = paciente;
        this.fecha = fecha;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Profesional getProfesional() { return profesional; }
    public void setProfesional(Profesional profesional) { this.profesional = profesional; }
    public Paciente getPaciente() { return paciente; }
    public void setPaciente(Paciente paciente) { this.paciente = paciente; }
    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof Cita other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Cita.class.hashCode();
    }

    @Override
    public String toString() {
        return "Cita{id=" + id + ", fecha=" + fecha + "}";
    }
}
