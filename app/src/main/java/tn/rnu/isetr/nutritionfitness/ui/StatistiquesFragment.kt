package tn.rnu.isetr.nutritionfitness.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.local.WeightLogEntity
import tn.rnu.isetr.nutritionfitness.data.repository.SportRepository
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.StatistiquesViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.StatsUiState
import tn.rnu.isetr.nutritionfitness.viewmodel.SportActionState

/**
 * US37 — Statistiques : un seul appel GET /api/clients/statistiques?jours=
 * ramène objectif, poids actuel, courbe (kg) et barres (kcal) ;
 * sélecteur 7 / 30 / 90 jours ; saisie de poids POST /api/clients/poids (201).
 */
class StatistiquesFragment : Fragment() {

    private val statsViewModel: StatistiquesViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
    private val authViewModel: AuthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    private lateinit var loadingState: View
    private lateinit var errorState: View
    private lateinit var content: View
    private lateinit var emptyText: TextView
    private lateinit var statusText: TextView
    private var selectedJours: Int = 7

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_statistiques, container, false)

    override fun onResume() {
        super.onResume()
        // Rafraîchit les stats à chaque retour sur l'écran (ex: après ajout d'activité ou de pesée)
        statsViewModel.load(selectedJours)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadingState = view.findViewById(R.id.statsLoadingState)
        errorState   = view.findViewById(R.id.statsErrorState)
        content      = view.findViewById(R.id.statsScroll)
        emptyText    = view.findViewById(R.id.statsEmptyText)
        statusText   = view.findViewById(R.id.statsStatusText)

        val b7  = view.findViewById<Button>(R.id.statsJours7Btn)
        val b30 = view.findViewById<Button>(R.id.statsJours30Btn)
        val b90 = view.findViewById<Button>(R.id.statsJours90Btn)

        fun select(jours: Int) {
            selectedJours = jours
            styleSelector(b7, b30, b90, jours)
            statsViewModel.load(jours)
        }
        b7.setOnClickListener  { select(7) }
        b30.setOnClickListener { select(30) }
        b90.setOnClickListener { select(90) }

        view.findViewById<Button>(R.id.statsErrorRetryBtn).setOnClickListener {
            statsViewModel.load()
        }
        view.findViewById<Button>(R.id.statsAddPoidsBtn).setOnClickListener {
            showPoidsDialog()
        }

        styleSelector(b7, b30, b90, 7)
        statsViewModel.load(7)

        statsViewModel.state.observe(viewLifecycleOwner) { state ->
            when (state) {
                is StatsUiState.Loading -> showView(loadingState)
                is StatsUiState.Ready   -> {
                    emptyText.visibility = View.GONE
                    bindStats(state.stats, state.jours)
                    showView(content)
                }
                is StatsUiState.Empty   -> {
                    emptyText.visibility = View.VISIBLE
                    clearCharts()
                    showView(content)
                }
                is StatsUiState.Error   -> {
                    view.findViewById<TextView>(R.id.statsErrorMessage).text = state.message
                    if (state.isUnauthorized) {
                        Toast.makeText(requireContext(),
                            "Session expirée, veuillez vous reconnecter.", Toast.LENGTH_LONG).show()
                        authViewModel.invalidateLocalSession()
                    }
                    showView(errorState)
                }
            }
        }

        statsViewModel.poidsActionState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is SportActionState.Error -> {
                    statusText.text = state.message
                    statusText.visibility = View.VISIBLE
                    if (state.isUnauthorized) authViewModel.invalidateLocalSession()
                    statsViewModel.clearPoidsActionState()
                }
                else -> Unit
            }
        }
    }

    private fun bindStats(
        stats: tn.rnu.isetr.nutritionfitness.data.remote.StatistiquesBundle,
        jours: Int
    ) {
        requireView().findViewById<TextView>(R.id.statsObjectifText).text =
            "Objectif : ${stats.objectif ?: "—"}"
        requireView().findViewById<TextView>(R.id.statsPoidsActuelText).text =
            stats.poidsActuel?.let { "Poids actuel : $it kg" } ?: "Poids actuel : — kg"
        requireView().findViewById<TextView>(R.id.statsTotauxText).text =
            "Période : $jours jours · Minutes sportives : ${stats.totalMinutes ?: 0} · " +
            "Calories dépensées : ${stats.totalCalories ?: 0} kcal"

        // Courbe poids (kg) : réutilise le graphique existant
        val poidsLogs = stats.courbePoids
            .filter { it.poids != null && it.date != null }
            .sortedByDescending { it.date }
            .map { WeightLogEntity(userEmail = "", weightKg = it.poids!!, dateIso = it.date.toString()) }
        requireView().findViewById<WeightChartView>(R.id.statsWeightChart).setLogs(poidsLogs)

        // Barres calories (kcal)
        requireView().findViewById<CaloriesBarChartView>(R.id.statsCaloriesChart)
            .setPoints(stats.barresCalories)
    }

    private fun clearCharts() {
        requireView().findViewById<WeightChartView>(R.id.statsWeightChart).setLogs(emptyList())
        requireView().findViewById<CaloriesBarChartView>(R.id.statsCaloriesChart)
            .setPoints(emptyList())
    }

    private fun styleSelector(b7: Button, b30: Button, b90: Button, jours: Int) {
        fun Button.style(active: Boolean) {
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                if (active) 0xFF39795A.toInt() else 0xFFE8F5E9.toInt()
            )
            setTextColor(if (active) 0xFFFFFFFF.toInt() else 0xFF39795A.toInt())
        }
        b7.style(jours == 7)
        b30.style(jours == 30)
        b90.style(jours == 90)
    }

    private fun showPoidsDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_poids_form, null)
        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).create()

        val poidsInput = dialogView.findViewById<EditText>(R.id.poidsFormValueInput)
        val dateInput  = dialogView.findViewById<EditText>(R.id.poidsFormDateInput)
        val noteInput  = dialogView.findViewById<EditText>(R.id.poidsFormNoteInput)
        val status     = dialogView.findViewById<TextView>(R.id.poidsFormStatus)
        val submit     = dialogView.findViewById<Button>(R.id.poidsFormSubmitBtn)

        SportUiHelpers.attachDatePicker(requireContext(), dateInput)
        dateInput.tag = SportRepository.todayIso()
        dateInput.setText(
            java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        )

        submit.setOnClickListener {
            val poids = poidsInput.text.toString().replace(',', '.').toDoubleOrNull()
            val dateIso = SportUiHelpers.isoOrNull(dateInput) ?: SportRepository.todayIso()
            when {
                poids == null || poids !in 20.0..400.0 -> {
                    status.text = "Poids invalide (20–400 kg)."
                    status.visibility = View.VISIBLE
                }
                dateIso > SportRepository.todayIso() -> {
                    status.text = "La date ne peut pas être dans le futur."
                    status.visibility = View.VISIBLE
                }
                else -> {
                    status.visibility = View.GONE
                    statsViewModel.addPoids(poids, dateIso, noteInput.text.toString().trim().ifBlank { null })
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    private fun showView(target: View) {
        loadingState.visibility = if (target == loadingState) View.VISIBLE else View.GONE
        errorState.visibility   = if (target == errorState)   View.VISIBLE else View.GONE
        content.visibility     = if (target == content)     View.VISIBLE else View.GONE
    }
}
