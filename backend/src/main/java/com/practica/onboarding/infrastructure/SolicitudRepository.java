package com.practica.onboarding.infrastructure;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.practica.onboarding.domain.EstadoSolicitud;
import com.practica.onboarding.domain.Solicitud;

public interface SolicitudRepository extends JpaRepository<Solicitud, UUID> {

    @Query("""
            select count(s) from Solicitud s
            where s.numeroDocumento = :documento
              and s.fechaCreacion >= :desde
              and s.fechaCreacion < :hasta
            """)
    long contarCreadasEntre(@Param("documento") String numeroDocumento,
                            @Param("desde") Instant desde,
                            @Param("hasta") Instant hasta);

    @EntityGraph(attributePaths = "historial")
    Optional<Solicitud> findConHistorialById(UUID id);

    Page<Solicitud> findByEstado(EstadoSolicitud estado, Pageable pageable);
}
