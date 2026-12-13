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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Nómina de un profesional (N:1). */
@Entity
@Table(name = "nominas", indexes = @Index(name = "idx_nominas_profesional", columnList = "profesional_id"))
public class Nomina {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dinero_al_mes", nullable = false, precision = 10, scale = 2)
    private BigDecimal dineroAlMes;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profesional_id", nullable = false)
    private Profesional profesional;

    public Nomina() {
    }

    public Nomina(BigDecimal dineroAlMes, Profesional profesional) {
        this.dineroAlMes = dineroAlMes;
        this.profesional = profesional;
    }

    @PrePersist
    @PreUpdate
    void validate() {
        DomainValidation.requireNonNull(dineroAlMes, "dineroAlMes");
        if (dineroAlMes.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El dinero al mes no puede ser negativo");
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public BigDecimal getDineroAlMes() { return dineroAlMes; }
    public void setDineroAlMes(BigDecimal dineroAlMes) { this.dineroAlMes = dineroAlMes; }
    public Profesional getProfesional() { return profesional; }
    public void setProfesional(Profesional profesional) { this.profesional = profesional; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof Nomina other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Nomina.class.hashCode();
    }

    @Override
    public String toString() {
        return "Nomina{id=" + id + ", dineroAlMes=" + dineroAlMes + "}";
    }
}
