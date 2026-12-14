package tn.rnu.isetr.nutritionfitness.ui

import android.app.DatePickerDialog
import android.content.Context
import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient
import tn.rnu.isetr.nutritionfitness.dateToIso
import tn.rnu.isetr.nutritionfitness.viewmodel.ActivitesViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Calendar

/**
 * Helpers UI partagés par les écrans de suivi sportif
 * (catalogue, journal d'activités, statistiques, historique, comparaison).
 */
object SportUiHelpers {

    // ── Formatage dates ──────────────────────────────────────────────────────

    fun formatDateTime(date: LocalDateTime?): String {
        date ?: return ""
        return try {
            val today = java.time.LocalDate.now()
            if (date.toLocalDate() == today) {
                date.format(DateTimeFormatter.ofPattern("HH:mm"))
            } else {
                date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
            }
        } catch (_: Exception) {
            date.toString()
        }
    }

    // ── Sélecteur de dates (stocke l'ISO dans le tag de la vue) ─────────────

    fun attachDatePicker(context: Context, input: EditText, defaultDaysAgo: Long = 0) {
        input.isFocusable = false
        input.isClickable = true
        input.setOnClickListener {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -defaultDaysAgo.toInt())
            DatePickerDialog(context, { _, y, m, d ->
                val iso = "%04d-%02d-%02d".format(y, m + 1, d)
                input.setText("%02d/%02d/%04d".format(d, m + 1, y))
                input.tag = iso
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
                .show()
        }
    }

    fun isoOrNull(input: EditText): String? =
        (input.tag as? String)?.takeIf { it.isNotBlank() } ?: input.text.toString()
            .takeIf { it.isNotBlank() }?.let { dateToIso(it) }

    // ── Chargement photo exercice : backend /exercices/{photo} puis assets ──

    fun loadExercicePhoto(fragment: Fragment, imageView: android.widget.ImageView, photo: String?) {
        val name = photo?.trim().orEmpty()
        if (name.isEmpty()) return
        val ctx: Context = fragment.requireContext()
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                // 1. Photo servie par le backend
                try {
                    val request = Request.Builder().url(RetrofitClient.photoUrl(name)).build()
                    RetrofitClient.httpClient.newCall(request).execute().use { resp ->
                        if (resp.isSuccessful) {
                            resp.body?.byteStream()?.use { BitmapFactory.decodeStream(it) }
                        } else null
                    }
                } catch (_: Exception) {
                    null
                } ?: run {
                    // 2. Repli : photo locale embarquée dans assets/exercices
                    try {
                        ctx.assets.open("exercices/$name").use { BitmapFactory.decodeStream(it) }
                            ?: ctx.assets.open("exercices/${name.lowercase()}").use {
                                BitmapFactory.decodeStream(it)
                            }
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap)
                imageView.visibility = android.view.View.VISIBLE
            }
        }
    }

    // ── Libellés ─────────────────────────────────────────────────────────────

    fun labelNiveau(niveau: String?): String? {
        if (niveau.isNullOrBlank()) return null
        return when (niveau.lowercase()) {
            "debutant" -> "Niveau : Débutant"
            "intermediaire" -> "Niveau : Intermédiaire"
            "avance" -> "Niveau : Avancé"
            else -> "Niveau : $niveau"
        }
    }

    fun labelIntensite(intensite: String?): String = when (intensite?.uppercase()) {
        "FAIBLE" -> "Intensité faible"
        "MODEREE" -> "Intensité modérée"
        "ELEVEE" -> "Intensité élevée"
        else -> intensite.orEmpty()
    }

    /**
     * Dialogue d'ajout / modification d'activité.
     * - mode ajout : prefillExercice non null (bouton « enregistrer comme activité »)
     *   ou saisie libre (nom obligatoire).
     * - mode édition : editingId non null, tous les champs sont pré-remplis.
     */
    fun showActiviteForm(
        fragment: Fragment,
        activitesViewModel: ActivitesViewModel,
        prefillExercice: tn.rnu.isetr.nutritionfitness.data.remote.ExerciceCatalogueDto? = null,
        editingActivite: tn.rnu.isetr.nutritionfitness.data.remote.ActiviteDto? = null
    ) {
        val ctx = fragment.requireContext()
        val view = LayoutInflater.from(ctx).inflate(R.layout.dialog_activite_form, null)
        val dialog = AlertDialog.Builder(ctx).setView(view).create()

        val titre = view.findViewById<TextView>(R.id.formTitre)
        val exerciceLabel = view.findViewById<TextView>(R.id.formExerciceLabel)
        val nomInput = view.findViewById<EditText>(R.id.formNomInput)
        val dateInput = view.findViewById<EditText>(R.id.formDateInput)
        val dureeInput = view.findViewById<EditText>(R.id.formDureeInput)
        val intensiteSpinner = view.findViewById<android.widget.Spinner>(R.id.formIntensiteSpinner)
        val status = view.findViewById<TextView>(R.id.formStatus)
        val submit = view.findViewById<Button>(R.id.formSubmitBtn)

        val intensites = listOf("FAIBLE", "MODEREE", "ELEVEE")
        intensiteSpinner.adapter = ArrayAdapter(
            ctx, android.R.layout.simple_spinner_dropdown_item, intensites
        )

        attachDatePicker(ctx, dateInput)

        if (editingActivite != null) {
            titre.text = "Modifier l'activité"
            val label = listOfNotNull(
                editingActivite.exerciceNom,
                editingActivite.nom
            ).firstOrNull { it.isNotBlank() } ?: "Activité"
            exerciceLabel.text = "Exercice : $label"
            exerciceLabel.visibility = android.view.View.VISIBLE
            nomInput.visibility = android.view.View.GONE
            dateInput.tag = editingActivite.date?.toLocalDate()?.toString()
            dateInput.setText(
                editingActivite.date?.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")).orEmpty()
            )
            dureeInput.setText(editingActivite.dureeMinutes?.toString().orEmpty())
            intensiteSpinner.setSelection(
                intensites.indexOf(editingActivite.intensite?.uppercase() ?: "MODEREE")
                    .coerceAtLeast(0)
            )
        } else if (prefillExercice != null) {
            titre.text = "Enregistrer comme activité"
            exerciceLabel.text = "Exercice : ${prefillExercice.nom.orEmpty()}"
            exerciceLabel.visibility = android.view.View.VISIBLE
            nomInput.visibility = android.view.View.GONE
            dateInput.tag = java.time.LocalDate.now().toString()
            dateInput.setText(
                java.time.LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
            )
        } else {
            titre.text = "Nouvelle activité"
            dateInput.tag = java.time.LocalDate.now().toString()
            dateInput.setText(
                java.time.LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
            )
        }

        submit.setOnClickListener {
            status.visibility = android.view.View.GONE
            val duree = dureeInput.text.toString().trim().toIntOrNull()
            val intensite = intensites[intensiteSpinner.selectedItemPosition]
            val dateIso = isoOrNull(dateInput)
            val nom = nomInput.text.toString().trim()

            if (editingActivite?.id != null) {
                activitesViewModel.updateActivite(
                    id = editingActivite.id!!,
                    nom = nom.takeIf { nomInput.visibility == android.view.View.VISIBLE },
                    dateIso = dateIso,
                    duree = duree,
                    intensite = intensite
                )
            } else {
                activitesViewModel.addActivite(
                    exerciceId = prefillExercice?.id,
                    nom = if (prefillExercice == null) nom else null,
                    dateIso = dateIso.orEmpty(),
                    duree = duree ?: 0,
                    intensite = intensite
                )
            }
        }

        // Observation du résultat d'écriture pendant la durée du dialogue.
        activitesViewModel.actionState.observe(fragment.viewLifecycleOwner) { state ->
            when (state) {
                is tn.rnu.isetr.nutritionfitness.viewmodel.SportActionState.Loading -> {
                    submit.isEnabled = false
                }
                is tn.rnu.isetr.nutritionfitness.viewmodel.SportActionState.Success -> {
                    submit.isEnabled = true
                    activitesViewModel.clearActionState()
                    android.widget.Toast.makeText(ctx, state.message, android.widget.Toast.LENGTH_LONG).show()
                    dialog.dismiss()
                }
                is tn.rnu.isetr.nutritionfitness.viewmodel.SportActionState.Error -> {
                    submit.isEnabled = true
                    status.text = state.message
                    status.visibility = android.view.View.VISIBLE
                }
                else -> Unit
            }
        }

        dialog.show()
    }
}
