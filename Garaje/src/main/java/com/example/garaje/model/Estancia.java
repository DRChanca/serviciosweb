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

import java.time.LocalDateTime;


@Entity
@Table(name = "estancias", indexes = {
        @Index(name = "idx_estancias_matricula", columnList = "matricula"),
        @Index(name = "idx_estancias_hora_salida", columnList = "hora_salida")
})
public class Estancia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String matricula;

    @Column(name = "hora_llegada", nullable = false)
    private LocalDateTime horaLlegada;

    @Column(name = "hora_salida")
    private LocalDateTime horaSalida;

    public Estancia() {
    }

    public Estancia(String matricula, LocalDateTime horaLlegada) {
        this(matricula, horaLlegada, null);
    }

    public Estancia(String matricula, LocalDateTime horaLlegada, LocalDateTime horaSalida) {
        this.matricula = matricula;
        this.horaLlegada = horaLlegada;
        this.horaSalida = horaSalida;
    }

    @PrePersist
    @PreUpdate
    void validate() {
        this.matricula = MatriculaRegistrada.normalizeMatricula(DomainValidation.requireText(this.matricula, "matricula"));
        DomainValidation.requireNonNull(this.horaLlegada, "horaLlegada");
        if (horaSalida != null && horaSalida.isBefore(horaLlegada)) {
            throw new IllegalArgumentException("La hora de salida no puede ser anterior a la hora de llegada");
        }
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

    public LocalDateTime getHoraLlegada() {
        return horaLlegada;
    }

    public void setHoraLlegada(LocalDateTime horaLlegada) {
        this.horaLlegada = horaLlegada;
    }

    public LocalDateTime getHoraSalida() {
        return horaSalida;
    }

    public void setHoraSalida(LocalDateTime horaSalida) {
        this.horaSalida = horaSalida;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Estancia other)) {
            return false;
        }
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Estancia.class.hashCode();
    }

    @Override
    public String toString() {
        return "Estancia{id=" + id + ", matricula='" + matricula + "', horaLlegada=" + horaLlegada
                + ", horaSalida=" + horaSalida + '}';
    }
}
