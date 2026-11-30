package com.practica.onboarding.infrastructure.padron;

public abstract sealed class PadronException extends RuntimeException
        permits PadronException.NoDisponible, PadronException.Timeout, PadronException.Rechazo {

    private static final long serialVersionUID = 1L;

    protected PadronException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    public static final class NoDisponible extends PadronException {
        private static final long serialVersionUID = 1L;

        public NoDisponible(String mensaje, Throwable causa) {
            super(mensaje, causa);
        }
    }

    public static final class Timeout extends PadronException {
        private static final long serialVersionUID = 1L;

        public Timeout(String mensaje, Throwable causa) {
            super(mensaje, causa);
        }
    }

    public static final class Rechazo extends PadronException {
        private static final long serialVersionUID = 1L;
        private final int status;

        public Rechazo(int status, Throwable causa) {
            super("El padrón rechazó la consulta con HTTP " + status, causa);
            this.status = status;
        }

        public int getStatus() {
            return status;
        }
    }
}
