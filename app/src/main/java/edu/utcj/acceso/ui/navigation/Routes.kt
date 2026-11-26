package edu.utcj.acceso.ui.navigation

import java.net.URLEncoder

object Routes {
    const val SPLASH = "splash"

    // Acceso (v3): login con cuenta, perfil fijo del teléfono y aviso de privacidad
    const val LOGIN = "login"
    const val PROFILE_SELECT = "profile_select"
    const val PRIVACY = "privacy"

    // Alumno
    const val STUDENT_REGISTER = "student_register"
    const val STUDENT_HOME = "student_home"
    const val DELETE_DATA = "delete_data?matricula={matricula}"

    // Personal de seguridad
    const val GUARD_UNLOCK = "guard_unlock"
    const val GUARD_PIN_SETUP = "guard_pin_setup"
    const val CHANGE_PIN = "change_pin"
    const val ADMIN = "admin"
    const val KIOSK = "kiosk"
    const val REAUTH = "reauth/{target}"
    const val MANUAL_ENTRY = "manual_entry?matricula={matricula}"
    const val EVAL_MODE = "eval_mode"

    fun deleteData(matricula: String? = null) =
        "delete_data?matricula=${URLEncoder.encode(matricula.orEmpty(), "UTF-8")}"

    fun manualEntry(matricula: String? = null) =
        "manual_entry?matricula=${URLEncoder.encode(matricula.orEmpty(), "UTF-8")}"

    fun reauth(target: String) = "reauth/$target"
}
