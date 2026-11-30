package com.practica.onboarding.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serializa las altas de un mismo documento con un advisory lock de PostgreSQL
 * que se libera al terminar la transacción en curso.
 */
@Component
public class BloqueoPorDocumento {

    private final JdbcTemplate jdbcTemplate;

    public BloqueoPorDocumento(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void bloquear(String numeroDocumento) {
        jdbcTemplate.query("select pg_advisory_xact_lock(hashtext(?))", rs -> { }, numeroDocumento);
    }
}
