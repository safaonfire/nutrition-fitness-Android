package tn.rnu.isetr.nutritionfitness.ui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.ComparaisonResume
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.ComparaisonUiState
import tn.rnu.isetr.nutritionfitness.viewmodel.ProgressViewModel

/**
 * US38 — Comparaison de deux périodes : deux résumés côte à côte
 * (poidsDebut/poidsFin/variationPoids, nombreActivites, minutesSportives,
 * caloriesDepensees — champs pouvant être null) avec état vide.
 */
class ComparaisonFragment : Fragment() {

    private val progressViewModel: ProgressViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
    private val authViewModel: AuthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_comparaison, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val p1debut = view.findViewById<EditText>(R.id.cmpP1DebutInput)
        val p1fin   = view.findViewById<EditText>(R.id.cmpP1FinInput)
        val p2debut = view.findViewById<EditText>(R.id.cmpP2DebutInput)
        val p2fin   = view.findViewById<EditText>(R.id.cmpP2FinInput)

        SportUiHelpers.attachDatePicker(requireContext(), p1debut, defaultDaysAgo = 60)
        SportUiHelpers.attachDatePicker(requireContext(), p1fin, defaultDaysAgo = 31)
        SportUiHelpers.attachDatePicker(requireContext(), p2debut, defaultDaysAgo = 30)
        SportUiHelpers.attachDatePicker(requireContext(), p2fin)

        val loading = view.findViewById<ProgressBar>(R.id.cmpLoading)
        val errorText = view.findViewById<TextView>(R.id.cmpErrorText)
        val emptyText = view.findViewById<TextView>(R.id.cmpEmptyText)
        val resultsRow = view.findViewById<LinearLayout>(R.id.cmpResultsRow)
        val card1 = view.findViewById<LinearLayout>(R.id.cmpCard1)
        val card2 = view.findViewById<LinearLayout>(R.id.cmpCard2)

        view.findViewById<Button>(R.id.cmpSubmitBtn).setOnClickListener {
            val d1 = SportUiHelpers.isoOrNull(p1debut)
            val f1 = SportUiHelpers.isoOrNull(p1fin)
            val d2 = SportUiHelpers.isoOrNull(p2debut)
            val f2 = SportUiHelpers.isoOrNull(p2fin)
            if (d1 == null || f1 == null || d2 == null || f2 == null) {
                errorText.text = "Veuillez sélectionner les quatre dates des deux périodes."
                errorText.visibility = View.VISIBLE
                return@setOnClickListener
            }
            errorText.visibility = View.GONE
            progressViewModel.comparer(d1, f1, d2, f2)
        }

        progressViewModel.comparaisonState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is ComparaisonUiState.Loading -> {
                    loading.visibility = View.VISIBLE
                    emptyText.visibility = View.GONE
                    resultsRow.visibility = View.GONE
                    errorText.visibility = View.GONE
                }
                is ComparaisonUiState.Ready -> {
                    loading.visibility = View.GONE
                    emptyText.visibility = View.GONE
                    fillCard(card1, "Période 1", state.bundle.periode1)
                    fillCard(card2, "Période 2", state.bundle.periode2)
                    resultsRow.visibility = View.VISIBLE
                }
                is ComparaisonUiState.Empty -> {
                    loading.visibility = View.GONE
                    resultsRow.visibility = View.GONE
                    emptyText.visibility = View.VISIBLE
                }
                is ComparaisonUiState.Error -> {
                    loading.visibility = View.GONE
                    resultsRow.visibility = View.GONE
                    emptyText.visibility = View.GONE
                    errorText.text = state.message
                    errorText.visibility = View.VISIBLE
                    if (state.isUnauthorized) {
                        Toast.makeText(requireContext(),
                            "Session expirée, veuillez vous reconnecter.", Toast.LENGTH_LONG).show()
                        authViewModel.invalidateLocalSession()
                    }
                }
                is ComparaisonUiState.Idle -> Unit
            }
        }
    }

    private fun fillCard(card: LinearLayout, titre: String, resume: ComparaisonResume?) {
        card.removeAllViews()
        card.addView(label(titre, 16f))
        if (resume == null) {
            card.addView(label("Aucune donnée", 13f))
            return
        }
        card.addView(label("Poids début : ${resume.poidsDebut ?: "—"} kg", 13f))
        card.addView(label("Poids fin : ${resume.poidsFin ?: "—"} kg", 13f))
        val variation = resume.variationPoids
        card.addView(label(
            "Variation : " + (variation?.let { "%+.1f kg".format(it) } ?: "—"), 13f
        ))
        card.addView(label("Activités : ${resume.nombreActivites ?: 0}", 13f))
        card.addView(label("Minutes sportives : ${resume.minutesSportives ?: 0}", 13f))
        card.addView(label("Calories dépensées : ${resume.caloriesDepensees?.toInt() ?: 0} kcal", 13f))
    }

    private fun label(text: String, size: Float): TextView = TextView(requireContext()).apply {
        this.text = text
        textSize = size
        setTextColor(Color.parseColor("#374151"))
        if (size >= 15f) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, 10, 0, 10)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }
}
