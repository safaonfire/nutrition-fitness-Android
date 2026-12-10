package tn.rnu.isetr.nutritionfitness

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.TextView

fun EditText.value(): String = text.toString().trim()

fun TextView.showStatusMessage(
    success: Boolean = false,
    error: String? = null,
    loading: Boolean = false,
    msg: String = ""
) {
    visibility = View.VISIBLE
    when {
        loading -> {
            text = msg.ifBlank { "Enregistrement…" }
            setTextColor(0xFF59665D.toInt())
        }
        success -> {
            text = msg
            setTextColor(0xFF2E7D32.toInt())
        }
        else -> {
            text = error ?: "Erreur inconnue."
            setTextColor(0xFFB3261E.toInt())
        }
    }
}

// ---------------------------------------------------------------------------
// Field validation helpers
// ---------------------------------------------------------------------------

typealias FieldValidator = (String) -> String?

fun TextView.applyError(error: String?) {
    if (error.isNullOrBlank()) {
        text = ""
        visibility = View.GONE
    } else {
        text = error
        visibility = View.VISIBLE
    }
}

fun EditText.validateNow(errorView: TextView, rule: FieldValidator): Boolean {
    val error = rule(value())
    errorView.applyError(error)
    return error.isNullOrBlank()
}

fun EditText.setupValidation(errorView: TextView, rule: FieldValidator) {
    var visited = false
    setOnFocusChangeListener { _, hasFocus ->
        if (!hasFocus) {
            visited = true
            errorView.applyError(rule(value()))
        }
    }
    addTextChangedListener(object : TextWatcher {
        override fun afterTextChanged(s: Editable?) {
            if (visited && isFocused) {
                errorView.applyError(rule(value()))
            }
        }
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
    })
}

// ---------------------------------------------------------------------------
// Reusable rules
// ---------------------------------------------------------------------------

fun requiredRule(label: String): FieldValidator = { s ->
    if (s.isBlank()) "$label est obligatoire." else null
}

fun emailRule(): FieldValidator = { s ->
    when {
        s.isBlank() -> "L'adresse email est obligatoire."
        !s.contains("@") -> "L'email doit contenir le signe '@'."
        !s.substringAfter("@", "").contains(".") -> "L'email doit contenir un domaine valide (ex: nom@example.com)."
        else -> null
    }
}

fun phoneRule(digitCount: Int = 8): FieldValidator = { s ->
    when {
        s.isBlank() -> "Le numéro de téléphone est obligatoire."
        !s.all { it.isDigit() } -> "Le téléphone doit contenir uniquement des chiffres."
        s.length != digitCount -> "Le téléphone doit contenir exactement $digitCount chiffres."
        else -> null
    }
}

fun passwordRule(minLength: Int = 8): FieldValidator = { s ->
    when {
        s.isBlank() -> "Le mot de passe est obligatoire."
        s.length < minLength || s.length > 12 -> "Le mot de passe doit contenir entre $minLength et 12 caractères."
        !s.any { it.isUpperCase() } -> "Le mot de passe doit contenir au moins une majuscule."
        !s.any { it.isLowerCase() } -> "Le mot de passe doit contenir au moins une minuscule."
        !s.any { it.isDigit() } -> "Le mot de passe doit contenir au moins un chiffre."
        !s.any { !it.isLetterOrDigit() } -> "Le mot de passe doit contenir au moins un symbole."
        else -> null
    }
}

fun intRule(label: String, min: Int, max: Int): FieldValidator = { s ->
    val n = s.toIntOrNull()
    when {
        s.isBlank() -> "$label est obligatoire."
        n == null -> "$label doit être un nombre entier."
        n < min || n > max -> "$label doit être compris entre $min et $max."
        else -> null
    }
}

fun doubleRule(label: String, min: Double, max: Double): FieldValidator = { s ->
    val d = s.toDoubleOrNull()
    when {
        s.isBlank() -> "$label est obligatoire."
        d == null -> "$label doit être un nombre valide."
        d < min || d > max -> "$label doit être compris entre $min et $max."
        else -> null
    }
}

/**
 * Valide une date au format JJ/MM/AAAA.
 */
fun dateRule(label: String = "La date de naissance", minYear: Int = 1900, minAgeYears: Int = 5): FieldValidator = { s ->
    when {
        s.isBlank() -> "$label est obligatoire."
        !s.matches(Regex("\\d{2}/\\d{2}/\\d{4}")) -> "Format attendu : JJ/MM/AAAA (ex: 15/04/1998)"
        else -> {
            val parts = s.split("/")
            val day   = parts[0].toIntOrNull() ?: 0
            val month = parts[1].toIntOrNull() ?: 0
            val year  = parts[2].toIntOrNull() ?: 0
            val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            when {
                month < 1 || month > 12          -> "Mois invalide (01–12)."
                day < 1 || day > 31              -> "Jour invalide (01–31)."
                year < minYear || year > currentYear - minAgeYears -> "Année invalide."
                else                             -> null
            }
        }
    }
}

/** Convertit JJ/MM/AAAA → YYYY-MM-DD pour l'API et Room. */
fun dateToIso(display: String): String {
    val parts = display.split("/")
    return if (parts.size == 3) "${parts[2]}-${parts[1]}-${parts[0]}" else display
}

/** Convertit YYYY-MM-DD → JJ/MM/AAAA pour l'affichage. */
fun isoToDisplay(iso: String): String {
    val parts = iso.split("-")
    return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else iso
}
