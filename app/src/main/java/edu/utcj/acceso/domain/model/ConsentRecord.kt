package edu.utcj.acceso.domain.model

data class ConsentRecord(
    val matricula: String,
    val version: String,
    val acceptedAtMs: Long,
    val accepted: Boolean
) {
    companion object {
        /**
         * 2.0.0: aviso sin biometría (acceso con QR).
         * 3.0.0: foto de credencial que toma el guardia (qué, para qué, dónde y cuánto tiempo).
         */
        const val CURRENT_VERSION = "3.0.0"
    }
}
