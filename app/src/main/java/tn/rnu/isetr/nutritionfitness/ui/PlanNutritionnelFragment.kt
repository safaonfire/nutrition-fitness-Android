package tn.rnu.isetr.nutritionfitness.ui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.PlanNutritionnelResponse
import tn.rnu.isetr.nutritionfitness.data.remote.PlanRepasDto
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.NutritionPlanViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.PlanUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Écran « Mon Plan Nutritionnel » : consultation en lecture seule du plan
 * hebdomadaire attribué par le nutritionniste (données 100 % réelles via
 * GET /api/clients/plan, session JSESSIONID).
 */
class PlanNutritionnelFragment : Fragment() {

    private val planViewModel: NutritionPlanViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
    private val authViewModel: AuthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    private var plan: PlanNutritionnelResponse? = null
    private var selectedDay: Int = currentDayNumber()

    // Vues
    private lateinit var loadingState: View
    private lateinit var emptyState: ScrollView
    private lateinit var errorState: ScrollView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var contentScroll: ScrollView
    private lateinit var mealsContainer: LinearLayout
    private lateinit var dayChips: LinearLayout
    private lateinit var notesCard: LinearLayout
    private lateinit var notesText: TextView
    private lateinit var notesToggle: TextView
    private lateinit var kcalProgress: ProgressBar

    private var notesExpanded = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_plan_nutritionnel, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadingState = view.findViewById(R.id.planLoadingState)
        emptyState = view.findViewById(R.id.planEmptyState)
        errorState = view.findViewById(R.id.planErrorState)
        swipeRefresh = view.findViewById(R.id.planSwipeRefresh)
        contentScroll = view.findViewById(R.id.planScroll)
        mealsContainer = view.findViewById(R.id.planMealsContainer)
        dayChips = view.findViewById(R.id.planDayChips)
        notesCard = view.findViewById(R.id.planNotesCard)
        notesText = view.findViewById(R.id.planNotesText)
        notesToggle = view.findViewById(R.id.planNotesToggle)
        kcalProgress = view.findViewById(R.id.dayKcalProgress)

        view.findViewById<Button>(R.id.planEmptyRefreshBtn).setOnClickListener {
            planViewModel.refresh()
        }
        view.findViewById<Button>(R.id.planErrorRetryBtn).setOnClickListener {
            planViewModel.refresh()
        }

        swipeRefresh.setColorSchemeColors(Color.parseColor("#2D5A27"))
        swipeRefresh.setOnRefreshListener { planViewModel.refresh() }

        notesToggle.setOnClickListener {
            notesExpanded = !notesExpanded
            notesText.maxLines = if (notesExpanded) Int.MAX_VALUE else 4
            notesToggle.text = if (notesExpanded) "Réduire" else "Lire la suite"
        }

        planViewModel.planState.observe(viewLifecycleOwner) { state ->
            swipeRefresh.isRefreshing = false
            when (state) {
                is PlanUiState.Loading -> {
                    if (plan == null) showView(loadingState) else showView(swipeRefresh)
                }
                is PlanUiState.Ready -> {
                    plan = state.plan
                    selectedDay = currentDayNumber()
                    bindPlan(state.plan)
                    showView(swipeRefresh)
                }
                is PlanUiState.Empty -> {
                    plan = null
                    showView(emptyState)
                }
                is PlanUiState.Error -> {
                    plan = null
                    view.findViewById<TextView>(R.id.planErrorMessage).text = state.message
                    if (state.isUnauthorized) {
                        Toast.makeText(
                            requireContext(),
                            "Votre session a expiré, veuillez vous reconnecter.",
                            Toast.LENGTH_LONG
                        ).show()
                        authViewModel.invalidateLocalSession()
                    }
                    showView(errorState)
                }
            }
        }
    }

    // ------------------------------------------------------------------
    //  LIAISON DU PLAN
    // ------------------------------------------------------------------

    private fun bindPlan(p: PlanNutritionnelResponse) {
        // Titre & période
        requireView().findViewById<TextView>(R.id.planTitle).text =
            p.titre?.takeIf { it.isNotBlank() } ?: "Mon Plan Nutritionnel"
        requireView().findViewById<TextView>(R.id.planPeriod).text = formatPeriode(p)

        // Nutritionniste & objectif
        val pro = p.nutritionniste
        requireView().findViewById<TextView>(R.id.planPro).text = if (pro != null) {
            val nomComplet = listOfNotNull(pro.prenom, pro.nom)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            if (nomComplet.isNotBlank()) "Suivi par $nomComplet" else ""
        } else ""
        requireView().findViewById<TextView>(R.id.planObjectif).text =
            p.objectif?.nomFr.orEmpty()

        // Cible journalière
        val kcalCible = p.kcalCible
        val cibles = mutableListOf<String>()
        if (kcalCible != null) cibles.add("${fmtInt(kcalCible)} kcal / jour")
        p.proteinesCible?.let { cibles.add("P ${fmtDouble(it)} g") }
        p.glucidesCible?.let { cibles.add("G ${fmtDouble(it)} g") }
        p.lipidesCible?.let { cibles.add("L ${fmtDouble(it)} g") }
        requireView().findViewById<TextView>(R.id.planKcalCible).text =
            if (cibles.isEmpty()) "" else "Objectif : ${cibles.joinToString("  ·  ")}"

        // Notes du nutritionniste
        val notes = p.notes?.trim().orEmpty()
        if (notes.isEmpty()) {
            notesCard.visibility = View.GONE
        } else {
            notesCard.visibility = View.VISIBLE
            notesExpanded = false
            notesText.maxLines = 4
            notesText.text = notes
            notesText.post {
                notesToggle.visibility =
                    if (notesText.lineCount > 4) View.VISIBLE else View.GONE
            }
        }

        buildDayChips(p)
        renderDay(p)
    }

    /** Construit les 7 pastilles de jour (pré-sélection du jour courant). */
    private fun buildDayChips(p: PlanNutritionnelResponse) {
        dayChips.removeAllViews()
        val joursAvecRepas = p.repas.map { it.jour }.toSet()

        for (jour in 1..7) {
            val chip = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = 12 }
            }

            val label = TextView(requireContext()).apply {
                text = DAY_SHORT[jour - 1]
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(46, 30, 46, 30)
                isClickable = true
                isFocusable = true
                minimumWidth = 132
                gravity = Gravity.CENTER
                contentDescription = DAY_FULL[jour - 1]
                setOnClickListener {
                    selectedDay = jour
                    styleDayChips()
                    renderDay(p)
                }
            }
            chip.addView(label)

            // Point indicateur : au moins un repas planifié ce jour-là
            val dot = View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(16, 16).apply {
                    topMargin = 18
                }
                background = resources.getDrawable(
                    R.drawable.circle_green_light, null
                ).mutate().apply {
                    setTint(Color.parseColor("#7BC142"))
                }
                visibility = if (jour in joursAvecRepas) View.VISIBLE else View.INVISIBLE
            }
            chip.addView(dot)

            label.tag = jour
            dayChips.addView(chip)
        }
        styleDayChips()
    }

    private fun styleDayChips() {
        for (i in 0 until dayChips.childCount) {
            val chipLayout = dayChips.getChildAt(i) as LinearLayout
            val label = chipLayout.getChildAt(0) as TextView
            val jour = label.tag as Int
            if (jour == selectedDay) {
                label.background = resources.getDrawable(R.drawable.bg_day_selected, null)
                label.setTextColor(Color.WHITE)
            } else {
                label.background = resources.getDrawable(R.drawable.bg_day_normal, null)
                label.setTextColor(Color.parseColor("#2D5A27"))
            }
        }
    }

    /** Affiche totaux + cartes des repas du jour sélectionné. */
    private fun renderDay(p: PlanNutritionnelResponse) {
        val repasJour = p.repas.filter { it.jour == selectedDay }

        // Totaux du jour (macros × nbPortions)
        var kcal = 0.0; var prot = 0.0; var gluc = 0.0; var lip = 0.0
        repasJour.forEach {
            kcal += it.kcal * it.nbPortions
            prot += it.proteines * it.nbPortions
            gluc += it.glucides * it.nbPortions
            lip += it.lipides * it.nbPortions
        }
        requireView().findViewById<TextView>(R.id.dayTotalKcal).text = "${fmtInt(kcal)}"
        requireView().findViewById<TextView>(R.id.dayTotalProteines).text = fmtDouble(prot)
        requireView().findViewById<TextView>(R.id.dayTotalGlucides).text = fmtDouble(gluc)
        requireView().findViewById<TextView>(R.id.dayTotalLipides).text = fmtDouble(lip)

        if (p.kcalCible != null && p.kcalCible > 0) {
            kcalProgress.visibility = View.VISIBLE
            val pct = (kcal / p.kcalCible * 100).toInt().coerceIn(0, 100)
            kcalProgress.progress = pct
        } else {
            kcalProgress.visibility = View.GONE
        }

        mealsContainer.removeAllViews()

        if (p.repas.isEmpty()) {
            // Plan en cours de préparation
            addInfoCard(
                "Votre plan est en cours de préparation par votre nutritionniste.\n" +
                        "Revenez un peu plus tard ou actualisez la page."
            )
            return
        }

        // Ordre chronologique : PD, Déj, Dîner, puis Collation si présente
        val ordre = listOf("PETIT_DEJEUNER", "DEJEUNER", "DINER", "COLLATION")
        val hasCollation = repasJour.any { it.typeRepas == "COLLATION" }
        val creneaux = ordre.filter { it != "COLLATION" || hasCollation }

        for (type in creneaux) {
            val repas = repasJour.filter { it.typeRepas == type }
                .sortedBy { it.id }
            if (repas.isEmpty()) {
                addCreneauVide(type)
            } else {
                repas.forEach { addMealCard(it) }
            }
        }
    }

    // ------------------------------------------------------------------
    //  CONSTRUCTION DES CARTES
    // ------------------------------------------------------------------

    private fun addCreneauVide(type: String) {
        val tv = TextView(requireContext()).apply {
            text = "${labelTypeRepas(type)} — Aucun repas planifié pour ce créneau"
            textSize = 14f
            setTextColor(Color.parseColor("#6B7280"))
            setPadding(24, 48, 24, 48)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        mealsContainer.addView(tv)
    }

    private fun addInfoCard(message: String) {
        val card = LinearLayout(requireContext()).apply {
            background = resources.getDrawable(R.drawable.card_white_rounded, null)
            orientation = LinearLayout.VERTICAL
            setPadding(56, 56, 56, 56)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        card.addView(TextView(requireContext()).apply {
            text = message
            textSize = 15f
            setTextColor(Color.parseColor("#1A1A1A"))
        })
        mealsContainer.addView(card)
    }

    private fun addMealCard(repas: PlanRepasDto) {
        val view = layoutInflater.inflate(R.layout.item_plan_meal, mealsContainer, false)

        view.findViewById<TextView>(R.id.mealTypeBadge).text =
            "  ${labelTypeRepas(repas.typeRepas)}"
        view.findViewById<TextView>(R.id.mealPlatNom).text = repas.platNom
        view.findViewById<TextView>(R.id.mealPortions).text = formatPortions(repas.nbPortions)

        val kcal = repas.kcal * repas.nbPortions
        view.findViewById<TextView>(R.id.mealKcal).text = "${fmtInt(kcal)} kcal"
        view.findViewById<TextView>(R.id.mealMacros).text =
            "P ${fmtDouble(repas.proteines * repas.nbPortions)}g · " +
            "G ${fmtDouble(repas.glucides * repas.nbPortions)}g · " +
            "L ${fmtDouble(repas.lipides * repas.nbPortions)}g"

        // Aperçu des aliments et quantités réelles (× nbPortions)
        val preview = repas.aliments.take(4).joinToString("\n") { a ->
            "• ${a.nom} — ${fmtQuantity(a.quantiteG * repas.nbPortions)}"
        } + if (repas.aliments.size > 4) "\n…" else ""
        view.findViewById<TextView>(R.id.mealAlimentsPreview).text = preview

        view.setOnClickListener { showMealDetail(repas) }
        view.findViewById<TextView>(R.id.mealSeeDetail).setOnClickListener {
            showMealDetail(repas)
        }

        mealsContainer.addView(view)
    }

    // ------------------------------------------------------------------
    //  DÉTAIL D'UN REPAS (dialogue)
    // ------------------------------------------------------------------

    private fun showMealDetail(repas: PlanRepasDto) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_meal_detail, null)
        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).create()

        dialogView.findViewById<TextView>(R.id.detailTypeBadge).text =
            "  ${labelTypeRepas(repas.typeRepas)}"
        dialogView.findViewById<TextView>(R.id.detailPlatNom).text = repas.platNom
        dialogView.findViewById<TextView>(R.id.detailPortions).text =
            formatPortions(repas.nbPortions)

        dialogView.findViewById<TextView>(R.id.detailKcal).text =
            "${fmtInt(repas.kcal * repas.nbPortions)} kcal"
        dialogView.findViewById<TextView>(R.id.detailProteines).text =
            "${fmtDouble(repas.proteines * repas.nbPortions)} g"
        dialogView.findViewById<TextView>(R.id.detailGlucides).text =
            "${fmtDouble(repas.glucides * repas.nbPortions)} g"
        dialogView.findViewById<TextView>(R.id.detailLipides).text =
            "${fmtDouble(repas.lipides * repas.nbPortions)} g"
        dialogView.findViewById<TextView>(R.id.detailFibres).text =
            if (repas.fibres != null) "Fibres : ${fmtDouble(repas.fibres * repas.nbPortions)} g" else ""

        // Aliments et quantités ajustées aux portions
        dialogView.findViewById<TextView>(R.id.detailAliments).text =
            if (repas.aliments.isEmpty()) "Composition détaillée non renseignée pour ce plat."
            else repas.aliments.joinToString("\n") { a ->
                val kcalA = a.kcal * repas.nbPortions
                "• ${a.nom} — ${fmtQuantity(a.quantiteG * repas.nbPortions)} (${fmtInt(kcalA)} kcal)"
            }

        val desc = repas.platDescription?.trim().orEmpty()
        if (desc.isNotEmpty()) {
            dialogView.findViewById<TextView>(R.id.detailDescriptionTitle).visibility = View.VISIBLE
            dialogView.findViewById<TextView>(R.id.detailDescription).apply {
                visibility = View.VISIBLE
                text = desc
            }
        }
        val instr = repas.platInstructions?.trim().orEmpty()
        if (instr.isNotEmpty()) {
            dialogView.findViewById<TextView>(R.id.detailInstructionsTitle).visibility = View.VISIBLE
            dialogView.findViewById<TextView>(R.id.detailInstructions).apply {
                visibility = View.VISIBLE
                text = instr
            }
        }

        dialogView.findViewById<Button>(R.id.detailCloseBtn).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    // ------------------------------------------------------------------
    //  HELPERS
    // ------------------------------------------------------------------

    private fun showView(v: View) {
        loadingState.visibility = if (v == loadingState) View.VISIBLE else View.GONE
        emptyState.visibility = if (v == emptyState) View.VISIBLE else View.GONE
        errorState.visibility = if (v == errorState) View.VISIBLE else View.GONE
        swipeRefresh.visibility = if (v == swipeRefresh) View.VISIBLE else View.GONE
    }

    private fun currentDayNumber(): Int {
        val dow = LocalDate.now().dayOfWeek // MONDAY..SUNDAY
        return dow.value // 1 = lundi ... 7 = dimanche
    }

    private fun formatPeriode(p: PlanNutritionnelResponse): String {
        return try {
            val debut = LocalDate.parse(p.dateDebut)
            val fmt = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.FRENCH)
            val fin = p.dateFin?.let { LocalDate.parse(it) }
            if (fin != null) {
                "Du ${debut.format(DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH))} au ${fin.format(fmt)}"
            } else {
                "À partir du ${debut.format(fmt)}"
            }
        } catch (_: Exception) {
            p.dateDebut.orEmpty()
        }
    }

    private fun labelTypeRepas(type: String): String = when (type) {
        "PETIT_DEJEUNER" -> "🍳 Petit-déjeuner"
        "DEJEUNER" -> "🥗 Déjeuner"
        "DINER" -> "🍽️ Dîner"
        "COLLATION" -> "🍎 Collation"
        else -> type
    }

    private fun formatPortions(nb: Double): String {
        val s = if (nb == nb.toLong().toDouble()) nb.toLong().toString()
        else fmtDouble(nb)
        return if (nb <= 1.0) "$s portion" else "$s portions"
    }

    /** 60.0 -> "60 g", 0.2 -> "20 g" (ml pour liquides gérés simplement en g). */
    private fun fmtQuantity(g: Double): String =
        if (g >= 10) "${fmtInt(g)} g" else "${fmtDouble(g)} g"

    private fun fmtInt(d: Double): String =
        kotlin.math.round(d).toLong().toString()

    private fun fmtInt(i: Int): String = i.toString()

    private fun fmtDouble(d: Double): String {
        val rounded = kotlin.math.round(d * 10.0) / 10.0
        return if (rounded == rounded.toLong().toDouble())
            rounded.toLong().toString()
        else String.format(Locale.FRENCH, "%.1f", rounded).replace('.', ',')
    }

    companion object {
        private val DAY_SHORT = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")
        private val DAY_FULL = listOf(
            "Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"
        )
    }
}
