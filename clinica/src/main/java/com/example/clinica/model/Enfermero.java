package com.example.clinica.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Enfermero de la clínica: sin atributos propios. Puede tener hasta {@value #MAX_COCHES} coche. */
@Entity
@Table(name = "enfermeros")
public class Enfermero extends Profesional {

    public static final int MAX_COCHES = 1;

    public Enfermero() {
    }

    public Enfermero(String nombre, Usuario usuario) {
        super(nombre, usuario);
    }

    @Override
    public int getMaxCoches() {
        return MAX_COCHES;
    }

    @Override
    public String toString() {
        return "Enfermero{id=" + getId() + ", nombre='" + getNombre() + "'}";
    }
}
