package com.example.clinica.dto;

import org.hibernate.proxy.HibernateProxy;

import java.util.function.Function;

/**
 * Extrae el identificador de relaciones JPA perezosas sin disparar su inicialización
 * (necesario porque {@code spring.jpa.open-in-view=false}).
 */
public final class EntityIds {

    private EntityIds() {
    }

    public static <T> Long of(T entity, Function<T, Long> idGetter) {
        if (entity == null) {
            return null;
        }
        if (entity instanceof HibernateProxy proxy) {
            return (Long) proxy.getHibernateLazyInitializer().getIdentifier();
        }
        return idGetter.apply(entity);
    }
}
