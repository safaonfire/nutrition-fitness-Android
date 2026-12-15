package tn.rnu.isetr.nutritionfitness.ui

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import tn.rnu.isetr.nutritionfitness.HomeActivity
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.ActiviteDto
import tn.rnu.isetr.nutritionfitness.viewmodel.ActivitesViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.JournalUiState
import tn.rnu.isetr.nutritionfitness.viewmodel.SportActionState

/**
 * US20 + US22 — Journal d'activités personnel :
 * liste chronologique (récent → ancien), totaux totalMinutes / totalCalories
 * en en-tête, filtre par période (debut / fin), modifier et supprimer.
 * Les calories sont toujours celles calculées par le backend.
 */
class ActivitesJournalFragment : Fragment() {

    private val activitesViewModel: ActivitesViewModel by activityViewModels {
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
    private lateinit var listContainer: LinearLayout
    private lateinit var debutInput: EditText
    private lateinit var finInput: EditText

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_activites_journal, container, false)

    override fun onResume() {
        super.onResume()
        // Rafraîchit le journal à chaque retour sur l'écran (ex: après enregistrement
        // d'une activité depuis la bibliothèque d'exercices).
        activitesViewModel.refresh(null, null)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadingState = view.findViewById(R.id.actLoadingState)
        errorState   = view.findViewById(R.id.actErrorState)
        content      = view.findViewById(R.id.actScroll)
        emptyText    = view.findViewById(R.id.actEmptyText)
        statusText   = view.findViewById(R.id.actStatusText)
        listContainer = view.findViewById(R.id.actListContainer)
        debutInput   = view.findViewById(R.id.actDebutInput)
        finInput     = view.findViewById(R.id.actFinInput)

        SportUiHelpers.attachDatePicker(requireContext(), debutInput, defaultDaysAgo = 30)
        SportUiHelpers.attachDatePicker(requireContext(), finInput)

        view.findViewById<Button>(R.id.actAddBtn).setOnClickListener {
            (activity as? HomeActivity)?.navigateToExercices()
        }
        view.findViewById<Button>(R.id.actFilterBtn).setOnClickListener { applyFilter() }
        view.findViewById<Button>(R.id.actFilterResetBtn).setOnClickListener {
            debutInput.setText(""); debutInput.tag = null
            finInput.setText(""); finInput.tag = null
            activitesViewModel.refresh(null, null)
        }
        view.findViewById<Button>(R.id.actErrorRetryBtn).setOnClickListener {
            activitesViewModel.refresh(null, null)
        }

        activitesViewModel.journalState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is JournalUiState.Loading -> showView(loadingState)
                is JournalUiState.Ready   -> {
                    bindJournal(state)
                    showView(content)
                }
                is JournalUiState.Empty   -> {
                    listContainer.removeAllViews()
                    view.findViewById<TextView>(R.id.actTotalMinutes).text = "0"
                    view.findViewById<TextView>(R.id.actTotalCalories).text = "0"
                    emptyText.visibility = View.VISIBLE
                    showView(content)
                }
                is JournalUiState.Error   -> {
                    view.findViewById<TextView>(R.id.actErrorMessage).text = state.message
                    if (state.isUnauthorized) {
                        Toast.makeText(requireContext(),
                            "Session expirée, veuillez vous reconnecter.", Toast.LENGTH_LONG).show()
                        authViewModel.invalidateLocalSession()
                    }
                    showView(errorState)
                }
            }
        }

        // Statut des écritures hors dialogue (suppression notamment)
        activitesViewModel.actionState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is SportActionState.Success -> {
                    statusText.visibility = View.GONE
                    Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
                    activitesViewModel.clearActionState()
                }
                is SportActionState.Error -> {
                    statusText.text = state.message
                    statusText.visibility = View.VISIBLE
                    if (state.isUnauthorized) authViewModel.invalidateLocalSession()
                    activitesViewModel.clearActionState()
                }
                else -> Unit
            }
        }
    }

    private fun applyFilter() {
        activitesViewModel.refresh(SportUiHelpers.isoOrNull(debutInput),
                                    SportUiHelpers.isoOrNull(finInput))
    }

    private fun bindJournal(state: JournalUiState.Ready) {
        emptyText.visibility = View.GONE
        val journal = state.journal
        requireView().findViewById<TextView>(R.id.actTotalMinutes).text =
            journal.totalMinutes.toString()
        requireView().findViewById<TextView>(R.id.actTotalCalories).text =
            journal.totalCalories.toString()

        listContainer.removeAllViews()
        journal.activites.forEach { activite ->
            listContainer.addView(buildActiviteCard(activite))
        }
    }

    private fun buildActiviteCard(activite: ActiviteDto): View {
        val card = layoutInflater.inflate(R.layout.item_activite, listContainer, false)

        val titre = listOfNotNull(activite.exerciceNom, activite.nom)
            .firstOrNull { it.isNotBlank() } ?: "Activité"
        card.findViewById<TextView>(R.id.activiteNom).text = titre

        val meta = listOf(
            SportUiHelpers.formatDateTime(activite.date).takeIf { it.isNotBlank() },
            activite.dureeMinutes?.let { "$it min" },
            SportUiHelpers.labelIntensite(activite.intensite).takeIf { it.isNotBlank() }
        ).filterNotNull().joinToString(" · ")
        card.findViewById<TextView>(R.id.activiteMeta).text = meta

        card.findViewById<TextView>(R.id.activiteKcal).text =
            activite.calories?.let { "${it.toInt()} kcal" } ?: "kcal : —"

        card.findViewById<Button>(R.id.activiteEditBtn).setOnClickListener {
            SportUiHelpers.showActiviteForm(
                this@ActivitesJournalFragment, activitesViewModel,
                editingActivite = activite
            )
        }
        card.findViewById<Button>(R.id.activiteDeleteBtn).setOnClickListener {
            confirmDelete(activite)
        }
        return card
    }

    private fun confirmDelete(activite: ActiviteDto) {
        AlertDialog.Builder(requireContext())
            .setTitle("Supprimer l'activité")
            .setMessage("Supprimer définitivement « ${activite.exerciceNom ?: activite.nom ?: "cette activité"} » ?")
            .setPositiveButton("Supprimer") { _, _ ->
                activitesViewModel.deleteActivite(activite.id ?: return@setPositiveButton)
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun showView(target: View) {
        loadingState.visibility = if (target == loadingState) View.VISIBLE else View.GONE
        errorState.visibility   = if (target == errorState)   View.VISIBLE else View.GONE
        content.visibility     = if (target == content)     View.VISIBLE else View.GONE
    }
}
