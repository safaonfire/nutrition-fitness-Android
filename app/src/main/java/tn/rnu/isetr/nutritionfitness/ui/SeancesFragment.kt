package tn.rnu.isetr.nutritionfitness.ui

import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.ExerciceDto
import tn.rnu.isetr.nutritionfitness.data.remote.SeanceDto
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.SeanceUiState
import tn.rnu.isetr.nutritionfitness.viewmodel.SeanceViewModel

/**
 * Écran « Mes Séances » : liste des séances sportives assignées par le coach.
 * Affiche chaque exercice avec sa photo chargée depuis assets/exercices/.
 */
class SeancesFragment : Fragment() {

    private val seanceViewModel: SeanceViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
    private val authViewModel: AuthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    private lateinit var loadingState: View
    private lateinit var emptyState: ScrollView
    private lateinit var errorState: ScrollView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var listContainer: LinearLayout

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_seances, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadingState  = view.findViewById(R.id.seanceLoadingState)
        emptyState    = view.findViewById(R.id.seanceEmptyState)
        errorState    = view.findViewById(R.id.seanceErrorState)
        swipeRefresh  = view.findViewById(R.id.seanceSwipeRefresh)
        listContainer = view.findViewById(R.id.seanceListContainer)

        view.findViewById<Button>(R.id.seanceEmptyRefreshBtn).setOnClickListener {
            seanceViewModel.refresh()
        }
        view.findViewById<Button>(R.id.seanceErrorRetryBtn).setOnClickListener {
            seanceViewModel.refresh()
        }

        swipeRefresh.setColorSchemeColors(Color.parseColor("#2D5A27"))
        swipeRefresh.setOnRefreshListener { seanceViewModel.refresh() }

        seanceViewModel.state.observe(viewLifecycleOwner) { state ->
            swipeRefresh.isRefreshing = false
            when (state) {
                is SeanceUiState.Loading -> showView(loadingState)
                is SeanceUiState.Ready   -> {
                    bindSeances(state.seances)
                    showView(swipeRefresh)
                }
                is SeanceUiState.Empty   -> showView(emptyState)
                is SeanceUiState.Error   -> {
                    view.findViewById<TextView>(R.id.seanceErrorMessage).text = state.message
                    if (state.isUnauthorized) {
                        Toast.makeText(
                            requireContext(),
                            "Session expirée, veuillez vous reconnecter.",
                            Toast.LENGTH_LONG
                        ).show()
                        authViewModel.invalidateLocalSession()
                    }
                    showView(errorState)
                }
            }
        }
    }

    // ── Rendu de la liste ─────────────────────────────────────────────────────

    private fun bindSeances(seances: List<SeanceDto>) {
        listContainer.removeAllViews()
        seances.forEach { seance ->
            val card = layoutInflater.inflate(R.layout.item_seance, listContainer, false)

            card.findViewById<TextView>(R.id.seanceNom).text = seance.nom

            val dureeView = card.findViewById<TextView>(R.id.seanceDuree)
            if (seance.dureeMinutes != null && seance.dureeMinutes > 0) {
                dureeView.text = "${seance.dureeMinutes} min"
                dureeView.visibility = View.VISIBLE
            }

            val descView = card.findViewById<TextView>(R.id.seanceDescription)
            if (!seance.description.isNullOrBlank()) {
                descView.text = seance.description
                descView.visibility = View.VISIBLE
            }

            val nb = seance.exercices.size
            card.findViewById<TextView>(R.id.seanceNbExercices).text =
                if (nb <= 1) "$nb exercice" else "$nb exercices"

            val muscles = seance.exercices
                .mapNotNull { it.musclesCibles?.trim() }
                .filter { it.isNotBlank() }
                .flatMap { it.split(",") }
                .map { it.trim() }
                .distinct()
                .take(4)
                .joinToString(", ")
            val musclesView = card.findViewById<TextView>(R.id.seanceMuscles)
            if (muscles.isNotBlank()) {
                musclesView.text = muscles
                musclesView.visibility = View.VISIBLE
            }

            card.findViewById<Button>(R.id.seanceVoirBtn).setOnClickListener {
                showSeanceDetail(seance)
            }

            listContainer.addView(card)
        }
    }

    // ── Dialogue détail séance ────────────────────────────────────────────────

    private fun showSeanceDetail(seance: SeanceDto) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_seance_detail, null)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .create()

        dialogView.findViewById<TextView>(R.id.detailSeanceNom).text = seance.nom

        val dureeView = dialogView.findViewById<TextView>(R.id.detailSeanceDuree)
        if (seance.dureeMinutes != null && seance.dureeMinutes > 0) {
            dureeView.text = "⏱ ${seance.dureeMinutes} min"
            dureeView.visibility = View.VISIBLE
        }

        val nb = seance.exercices.size
        dialogView.findViewById<TextView>(R.id.detailSeanceNbExos).text =
            if (nb <= 1) "$nb exercice" else "$nb exercices"

        val descView = dialogView.findViewById<TextView>(R.id.detailSeanceDescription)
        if (!seance.description.isNullOrBlank()) {
            descView.text = seance.description
            descView.visibility = View.VISIBLE
        }

        val container = dialogView.findViewById<LinearLayout>(R.id.detailExercicesContainer)
        seance.exercices.forEach { exo ->
            container.addView(buildExerciceCard(exo))
        }

        dialogView.findViewById<Button>(R.id.detailSeanceCloseBtn).setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    // ── Construction d'une carte exercice ─────────────────────────────────────

    private fun buildExerciceCard(exo: ExerciceDto): View {
        val card = layoutInflater.inflate(R.layout.item_exercice, null, false)

        // ── Photo ──────────────────────────────────────────────────────────
        val photoView = card.findViewById<ImageView>(R.id.exoPhoto)
        val photoName = exo.photo?.trim()
        if (!photoName.isNullOrBlank()) {
            loadExercicePhoto(photoName, photoView)
        }

        // ── Nom ────────────────────────────────────────────────────────────
        card.findViewById<TextView>(R.id.exoNom).text = exo.nom

        // ── Niveau ────────────────────────────────────────────────────────
        val niveauView = card.findViewById<TextView>(R.id.exoNiveau)
        if (!exo.niveau.isNullOrBlank()) {
            niveauView.text = labelNiveau(exo.niveau)
            niveauView.visibility = View.VISIBLE
        }

        // ── Muscles ───────────────────────────────────────────────────────
        val musclesView = card.findViewById<TextView>(R.id.exoMuscles)
        if (!exo.musclesCibles.isNullOrBlank()) {
            musclesView.text = "💪 ${exo.musclesCibles}"
            musclesView.visibility = View.VISIBLE
        }

        // ── Séries ────────────────────────────────────────────────────────
        val seriesBox = card.findViewById<View>(R.id.exoSeriesBox)
        if (exo.series != null && exo.series > 0) {
            card.findViewById<TextView>(R.id.exoSeriesVal).text = exo.series.toString()
            seriesBox.visibility = View.VISIBLE
        }

        // ── Répétitions ───────────────────────────────────────────────────
        val repsBox = card.findViewById<View>(R.id.exoRepsBox)
        if (exo.repetitions != null && exo.repetitions > 0) {
            card.findViewById<TextView>(R.id.exoRepsVal).text = exo.repetitions.toString()
            repsBox.visibility = View.VISIBLE
        }

        // ── Repos ─────────────────────────────────────────────────────────
        val reposBox = card.findViewById<View>(R.id.exoReposBox)
        if (exo.reposSecondes != null && exo.reposSecondes > 0) {
            card.findViewById<TextView>(R.id.exoReposVal).text = exo.reposSecondes.toString()
            reposBox.visibility = View.VISIBLE
        }

        // ── Durée ─────────────────────────────────────────────────────────
        val dureeView = card.findViewById<TextView>(R.id.exoDuree)
        if (exo.dureeSecondes != null && exo.dureeSecondes > 0) {
            val min = exo.dureeSecondes / 60
            val sec = exo.dureeSecondes % 60
            dureeView.text = if (min > 0) "⏱ ${min}min ${sec}s" else "⏱ ${sec}s"
            dureeView.visibility = View.VISIBLE
        }

        // ── Description ───────────────────────────────────────────────────
        val descView = card.findViewById<TextView>(R.id.exoDescription)
        if (!exo.description.isNullOrBlank()) {
            descView.text = exo.description
            descView.visibility = View.VISIBLE
        }

        return card
    }

    /**
     * Charge la photo d'un exercice depuis assets/exercices/.
     *
     * Le backend stocke le nom de fichier tel quel (ex: "squat.jpg",
     * "Push-ups (Pompes).jpg"). On essaie d'abord le nom exact, puis
     * quelques variantes communes en cas de légère différence de casse.
     */
    private fun loadExercicePhoto(fileName: String, imageView: ImageView) {
        val candidates = listOf(
            "exercices/$fileName",
            "exercices/${fileName.lowercase()}",
            "exercices/${fileName.replaceFirstChar { it.uppercase() }}"
        )
        for (path in candidates) {
            try {
                requireContext().assets.open(path).use { stream ->
                    val bitmap = BitmapFactory.decodeStream(stream)
                    if (bitmap != null) {
                        imageView.setImageBitmap(bitmap)
                        imageView.visibility = View.VISIBLE
                        return
                    }
                }
            } catch (_: Exception) {
                // Try next candidate
            }
        }
        // No photo found — keep ImageView hidden (visibility="gone" in XML)
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun showView(target: View) {
        loadingState.visibility = if (target == loadingState)  View.VISIBLE else View.GONE
        emptyState.visibility   = if (target == emptyState)    View.VISIBLE else View.GONE
        errorState.visibility   = if (target == errorState)    View.VISIBLE else View.GONE
        swipeRefresh.visibility = if (target == swipeRefresh)  View.VISIBLE else View.GONE
    }

    private fun labelNiveau(niveau: String): String = when (niveau.lowercase()) {
        "debutant"      -> "Débutant"
        "intermediaire" -> "Intermédiaire"
        "avance"        -> "Avancé"
        else            -> niveau
    }
}
