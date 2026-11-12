package com.panaderia.domain;

/** Ciclo de vida de una empresa en la plataforma (RF-PL-02, RF-PL-05, RF-PL-07, RF-PL-08). */
public enum EstadoEmpresa {
    PENDIENTE(false), ACTIVA(true), SUSPENDIDA(false), DESACTIVADA(false), SOLICITUD_DE_BAJA(true), ARCHIVADA(false);

    private final boolean operativa;

    EstadoEmpresa(boolean operativa) {
        this.operativa = operativa;
    }

    /** Una empresa operativa permite iniciar sesión y trabajar; en SOLICITUD_DE_BAJA puede seguir operando y exportar sus datos. */
    public boolean isOperativa() {
        return operativa;
    }
}
