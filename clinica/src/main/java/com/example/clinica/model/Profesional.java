package com.example.clinica.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * Profesional de la clínica (abstracto). Se especializa en {@link Medico} y {@link Enfermero}
 * mediante herencia JPA {@code JOINED}: los datos comunes viven en {@code profesionales} y cada
 * subclase en su propia tabla enlazada por {@code id}. La cuenta {@code usuario} es opcional pero única (1:1).
 */
@Entity
@Table(name = "profesionales")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Profesional {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nombre;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", unique = true)
    private Usuario usuario;

    protected Profesional() {
    }

    protected Profesional(String nombre, Usuario usuario) {
        this.nombre = nombre;
        this.usuario = usuario;
    }

    @PrePersist
    @PreUpdate
    void validateProfesional() {
        this.nombre = DomainValidation.requireText(this.nombre, "nombre del profesional");
    }

    /** Número máximo de coches que este tipo de profesional puede tener en el garaje. */
    public abstract int getMaxCoches();

    /** Indica si, teniendo {@code cochesActuales}, el profesional puede meter un coche más. */
    public boolean puedeMeterMasCoches(int cochesActuales) {
        if (cochesActuales < 0) {
            throw new IllegalArgumentException("El número de coches actuales no puede ser negativo");
        }
        return cochesActuales < getMaxCoches();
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
        return o instanceof Profesional other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Profesional.class.hashCode();
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id + ", nombre='" + nombre + "'}";
    }
}
