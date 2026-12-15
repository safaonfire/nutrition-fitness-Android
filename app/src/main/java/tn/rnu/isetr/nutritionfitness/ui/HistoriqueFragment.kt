package tn.rnu.isetr.nutritionfitness.ui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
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
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.HistoriqueBundle
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.HistoriqueUiState
import tn.rnu.isetr.nutritionfitness.viewmodel.ProgressViewModel

/**
 * US38 — Historique consolidé : pesées, changements d'objectif et activités
 * sur la période (filtre debut/fin). Un bouton ouvre la comparaison
 * de deux périodes.
 */
class HistoriqueFragment : Fragment() {

    private val progressViewModel: ProgressViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
    private val authViewModel: AuthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    private lateinit var loadingState: View
    private lateinit var errorState: View
    private lateinit var content: View
    private lateinit var emptyText: TextView
    private lateinit var debutInput: EditText
    private lateinit var finInput: EditText

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_historique, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadingState = view.findViewById(R.id.histLoadingState)
        errorState   = view.findViewById(R.id.histErrorState)
        content      = view.findViewById(R.id.histScroll)
        emptyText    = view.findViewById(R.id.histEmptyText)
        debutInput   = view.findViewById(R.id.histDebutInput)
        finInput     = view.findViewById(R.id.histFinInput)

        SportUiHelpers.attachDatePicker(requireContext(), debutInput, defaultDaysAgo = 30)
        SportUiHelpers.attachDatePicker(requireContext(), finInput)

        view.findViewById<Button>(R.id.histFilterBtn).setOnClickListener {
            progressViewModel.refreshHistorique(
                SportUiHelpers.isoOrNull(debutInput), SportUiHelpers.isoOrNull(finInput)
            )
        }
        view.findViewById<Button>(R.id.histErrorRetryBtn).setOnClickListener {
            progressViewModel.refreshHistorique(null, null)
        }

        progressViewModel.historiqueState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is HistoriqueUiState.Loading -> showView(loadingState)
                is HistoriqueUiState.Ready   -> {
                    emptyText.visibility = View.GONE
                    bindSections(state.historique)
                    showView(content)
                }
                is HistoriqueUiState.Empty   -> {
                    clearSections()
                    emptyText.visibility = View.VISIBLE
                    showView(content)
                }
                is HistoriqueUiState.Error   -> {
                    view.findViewById<TextView>(R.id.histErrorMessage).text = state.message
                    if (state.isUnauthorized) {
                        Toast.makeText(requireContext(),
                            "Session expirée, veuillez vous reconnecter.", Toast.LENGTH_LONG).show()
                        authViewModel.invalidateLocalSession()
                    }
                    showView(errorState)
                }
            }
        }

        // Load AFTER observer is attached so no emission is missed
        progressViewModel.refreshHistorique(null, null)
    }

    private fun bindSections(h: HistoriqueBundle) {
        // ── Pesées ────────────────────────────────────────────────────────────
        bindSimpleSection(R.id.histPoidsCard, R.id.histPoidsContainer, h.poids.size) { container ->
            h.poids.forEach { entree ->
                container.addView(line(
                    "${SportUiHelpers.formatDateTime(entree.date)} · ${entree.poids ?: "—"} kg" +
                    (entree.note?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
                ))
            }
        }

        // ── Objectifs — toujours visible, affiche chaque changement ou "Aucun changement" ──
        val objectifsCard = requireView().findViewById<View>(R.id.histObjectifsCard)
        val objectifsContainer = requireView().findViewById<LinearLayout>(R.id.histObjectifsContainer)
        objectifsCard.visibility = View.VISIBLE
        objectifsContainer.removeAllViews()
        if (h.changementsObjectif.isEmpty()) {
            objectifsContainer.addView(line("Aucun changement d'objectif sur cette période."))
        } else {
            val validChangements = h.changementsObjectif.filter {
                !it.ancien.isNullOrBlank() || !it.nouveau.isNullOrBlank()
            }
            if (validChangements.isEmpty()) {
                objectifsContainer.addView(line("Aucun changement d'objectif sur cette période."))
            } else {
                validChangements.forEach { ch ->
                    objectifsContainer.addView(line(
                        "${SportUiHelpers.formatDateTime(ch.date)} : " +
                        "${labelObjectif(ch.ancien)} → ${labelObjectif(ch.nouveau)}"
                    ))
                }
            }
        }
    }

    private fun bindSimpleSection(
        cardId: Int, containerId: Int, count: Int, fill: (LinearLayout) -> Unit
    ) {
        val card = requireView().findViewById<View>(cardId)
        val container = requireView().findViewById<LinearLayout>(containerId)
        card.visibility = if (count == 0) View.GONE else View.VISIBLE
        container.removeAllViews()
        if (count > 0) fill(container)
    }

    private fun clearSections() {
        listOf(
            R.id.histPoidsCard to R.id.histPoidsContainer,
            R.id.histObjectifsCard to R.id.histObjectifsContainer
        ).forEach { (cardId, containerId) ->
            requireView().findViewById<View>(cardId).visibility = View.GONE
            requireView().findViewById<LinearLayout>(containerId).removeAllViews()
        }
    }

    private fun labelObjectif(code: String?): String = when (code?.lowercase()) {
        "perdre_poids"        -> "Perdre du poids"
        "gagne_poids"         -> "Prendre de la masse"
        "maintenir_masse"     -> "Maintenir le poids"
        "ameliorer_condition" -> "Améliorer ma condition"
        null, ""              -> "—"
        else                  -> code
    }

    private fun line(text: String): TextView = TextView(requireContext()).apply {
        this.text = text
        textSize = 13f
        setTextColor(Color.parseColor("#374151"))
        setTypeface(typeface, Typeface.NORMAL)
        setPadding(8, 14, 8, 14)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        gravity = Gravity.START
    }

    private fun showView(target: View) {
        loadingState.visibility = if (target == loadingState) View.VISIBLE else View.GONE
        errorState.visibility   = if (target == errorState)   View.VISIBLE else View.GONE
        content.visibility     = if (target == content)     View.VISIBLE else View.GONE
    }
}
