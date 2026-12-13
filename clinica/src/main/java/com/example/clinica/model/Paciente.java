package com.example.clinica.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/** Paciente de la clínica. La cuenta {@code usuario} es opcional pero única (relación 1:1). */
@Entity
@Table(name = "pacientes")
public class Paciente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", unique = true)
    private Usuario usuario;

    public Paciente() {
    }

    public Paciente(String nombre, Usuario usuario) {
        this.nombre = nombre;
        this.usuario = usuario;
    }

    @PrePersist
    @PreUpdate
    void validate() {
        this.nombre = DomainValidation.requireText(this.nombre, "nombre del paciente");
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof Paciente other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Paciente.class.hashCode();
    }

    @Override
    public String toString() {
        return "Paciente{id=" + id + ", nombre='" + nombre + "'}";
    }
}
