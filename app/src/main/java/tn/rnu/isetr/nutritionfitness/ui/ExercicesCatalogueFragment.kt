package tn.rnu.isetr.nutritionfitness.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.ExerciceCatalogueDto
import tn.rnu.isetr.nutritionfitness.data.repository.SportRepository
import tn.rnu.isetr.nutritionfitness.viewmodel.ActivitesViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.ExercicesUiState
import tn.rnu.isetr.nutritionfitness.viewmodel.ExercicesViewModel

/**
 * US19 — Bibliothèque d'exercices : recherche par nom et filtre par niveau,
 * photo servie par le backend (/exercices/{photo}), kcalReference30min affiché,
 * bouton « enregistrer comme activité » (US20).
 */
class ExercicesCatalogueFragment : Fragment() {

    private val exercicesViewModel: ExercicesViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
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
    private lateinit var listContainer: LinearLayout

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_exercices_catalogue, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadingState = view.findViewById(R.id.exoLoadingState)
        errorState   = view.findViewById(R.id.exoErrorState)
        content      = view.findViewById(R.id.exoScroll)
        emptyText    = view.findViewById(R.id.exoEmptyText)
        listContainer = view.findViewById(R.id.exoListContainer)

        val searchInput = view.findViewById<EditText>(R.id.exoSearchInput)
        val niveauSpinner = view.findViewById<Spinner>(R.id.exoNiveauSpinner)

        niveauSpinner.adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_dropdown_item,
            SportRepository.NIVEAUX.map { niveau ->
                if (niveau == SportRepository.NIVEAU_TOUS) "Tous les niveaux"
                else SportUiHelpers.labelNiveau(niveau)?.removePrefix("Niveau : ") ?: niveau
            }
        )

        view.findViewById<Button>(R.id.exoErrorRetryBtn).setOnClickListener {
            exercicesViewModel.refresh()
        }

        searchInput.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                exercicesViewModel.search(v.text.toString(), selectedNiveau(niveauSpinner))
                true
            } else false
        }
        niveauSpinner.onItemSelectedListener = object :
            android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: android.widget.AdapterView<*>?, v: View?, pos: Int, id: Long) {
                exercicesViewModel.search(searchInput.text.toString(), selectedNiveau(niveauSpinner))
            }
            override fun onNothingSelected(p: android.widget.AdapterView<*>?) {}
        }

        exercicesViewModel.state.observe(viewLifecycleOwner) { state ->
            when (state) {
                is ExercicesUiState.Loading -> showView(loadingState)
                is ExercicesUiState.Ready   -> {
                    emptyText.visibility = View.GONE
                    bindCatalogue(state.exercices)
                    showView(content)
                }
                is ExercicesUiState.Empty   -> {
                    listContainer.removeAllViews()
                    emptyText.visibility = View.VISIBLE
                    showView(content)
                }
                is ExercicesUiState.Error   -> {
                    view.findViewById<TextView>(R.id.exoErrorMessage).text = state.message
                    if (state.isUnauthorized) {
                        Toast.makeText(requireContext(),
                            "Session expirée, veuillez vous reconnecter.", Toast.LENGTH_LONG).show()
                        authViewModel.invalidateLocalSession()
                    }
                    showView(errorState)
                }
            }
        }
    }

    private fun selectedNiveau(spinner: Spinner): String? =
        SportRepository.NIVEAUX.getOrNull(spinner.selectedItemPosition)
            ?.takeIf { it != SportRepository.NIVEAU_TOUS }

    private fun bindCatalogue(exercices: List<ExerciceCatalogueDto>) {
        listContainer.removeAllViews()
        exercices.forEach { exo ->
            val card = layoutInflater.inflate(R.layout.item_exercice_catalogue, listContainer, false)

            SportUiHelpers.loadExercicePhoto(
                this, card.findViewById<ImageView>(R.id.cataloguePhoto), exo.photo
            )

            card.findViewById<TextView>(R.id.catalogueNom).text = exo.nom.orEmpty()

            val kcalBadge = card.findViewById<TextView>(R.id.catalogueKcalBadge)
            if (exo.kcalReference30min > 0) {
                kcalBadge.text = "≈ ${exo.kcalReference30min.toInt()} kcal / 30 min"
                kcalBadge.visibility = View.VISIBLE
            }

            card.findViewById<TextView>(R.id.catalogueNiveau).apply {
                text = SportUiHelpers.labelNiveau(exo.niveau)
                if (text.isNotBlank()) visibility = View.VISIBLE
            }

            card.findViewById<TextView>(R.id.catalogueMuscles).apply {
                if (!exo.musclesCibles.isNullOrBlank()) {
                    text = "💪 ${exo.musclesCibles}"
                    visibility = View.VISIBLE
                }
            }

            card.findViewById<TextView>(R.id.catalogueDescription).apply {
                if (!exo.description.isNullOrBlank()) {
                    text = exo.description
                    visibility = View.VISIBLE
                }
            }

            card.findViewById<Button>(R.id.catalogueAddActiviteBtn).setOnClickListener {
                SportUiHelpers.showActiviteForm(this@ExercicesCatalogueFragment,
                    activitesViewModel, prefillExercice = exo)
            }

            listContainer.addView(card)
        }
    }

    private fun showView(target: View) {
        loadingState.visibility = if (target == loadingState) View.VISIBLE else View.GONE
        errorState.visibility   = if (target == errorState)   View.VISIBLE else View.GONE
        content.visibility     = if (target == content)     View.VISIBLE else View.GONE
    }
}
