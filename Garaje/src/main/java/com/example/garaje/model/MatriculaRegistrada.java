package com.example.garaje.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * Matrícula dada de alta por un profesional de la clínica para poder usar el garaje.
 * El profesional se referencia solo por su id (vive en otro servicio).
 */
@Entity
@Table(name = "matriculas_registradas",
        indexes = @Index(name = "idx_matriculas_profesional", columnList = "profesional_id"))
public class MatriculaRegistrada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String matricula;

    @Column(name = "profesional_id", nullable = false)
    private Long profesionalId;

    public MatriculaRegistrada() {
    }

    public MatriculaRegistrada(String matricula, Long profesionalId) {
        this.matricula = matricula;
        this.profesionalId = profesionalId;
    }

    /** Normaliza una matrícula (recorta espacios y pasa a mayúsculas); {@code null} se devuelve tal cual. */
    public static String normalizeMatricula(String matricula) {
        return DomainValidation.normalizeMatricula(matricula);
    }

    @PrePersist
    @PreUpdate
    void validate() {
        this.matricula = normalizeMatricula(DomainValidation.requireText(this.matricula, "matricula"));
        DomainValidation.requireNonNull(this.profesionalId, "profesionalId");
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getMatricula() {
        return matricula;
    }

    public void setMatricula(String matricula) {
        this.matricula = matricula;
    }

    public Long getProfesionalId() {
        return profesionalId;
    }

    public void setProfesionalId(Long profesionalId) {
        this.profesionalId = profesionalId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MatriculaRegistrada other)) {
            return false;
        }
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return MatriculaRegistrada.class.hashCode();
    }

    @Override
    public String toString() {
        return "MatriculaRegistrada{id=" + id + ", matricula='" + matricula + "', profesionalId=" + profesionalId + '}';
    }
}
