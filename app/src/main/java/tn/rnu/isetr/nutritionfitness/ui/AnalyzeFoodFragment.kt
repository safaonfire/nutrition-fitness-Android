package tn.rnu.isetr.nutritionfitness.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import tn.rnu.isetr.nutritionfitness.HomeActivity
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.FoodAnalysisItem
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.FoodAnalysisUiState
import tn.rnu.isetr.nutritionfitness.viewmodel.FoodAnalysisViewModel
import java.io.ByteArrayOutputStream
import java.util.Locale

/**
 * Écran « Scanner mon repas » : le client choisit une photo dans sa galerie,
 * elle est envoyée à POST /api/client/analyze-food (backend -> webhook n8n -> IA)
 * et le résultat nutritionnel détaillé est affiché.
 */
class AnalyzeFoodFragment : Fragment() {

    private val foodViewModel: FoodAnalysisViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
    private val authViewModel: AuthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    private var selectedBitmap: Bitmap? = null
    private var selectedBytes: ByteArray? = null
    private var selectedFileName: String = "repas.jpg"

    // Vues d'états
    private lateinit var pickState: ScrollView
    private lateinit var readyState: ScrollView
    private lateinit var loadingState: View
    private lateinit var errorState: ScrollView
    private lateinit var resultState: ScrollView

    private val galleryLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: Uri? -> uri?.let { chargerImage(it) } }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_analyze_food, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        pickState = view.findViewById(R.id.analyzePickState)
        readyState = view.findViewById(R.id.analyzeReadyState)
        loadingState = view.findViewById(R.id.analyzeLoadingState)
        errorState = view.findViewById(R.id.analyzeErrorState)
        resultState = view.findViewById(R.id.analyzeResultState)

        view.findViewById<Button>(R.id.analyzePickBtn).setOnClickListener {
            galleryLauncher.launch("image/*")
        }
        view.findViewById<Button>(R.id.analyzeChangeBtn).setOnClickListener {
            galleryLauncher.launch("image/*")
        }
        view.findViewById<Button>(R.id.analyzeErrorNewImageBtn).setOnClickListener {
            galleryLauncher.launch("image/*")
        }
        view.findViewById<Button>(R.id.analyzeNewScanBtn).setOnClickListener {
            foodViewModel.reset()
            showView(pickState)
        }
        view.findViewById<Button>(R.id.analyzeHistoryBtn).setOnClickListener {
            (activity as? HomeActivity)?.navigateToScanHistory()
        }
        view.findViewById<Button>(R.id.analyzeLaunchBtn).setOnClickListener {
            val bytes = selectedBytes
            if (bytes == null) {
                Toast.makeText(requireContext(), "Choisissez d'abord une image.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            foodViewModel.analyser(bytes, selectedFileName)
        }
        view.findViewById<Button>(R.id.analyzeRetryBtn).setOnClickListener {
            val bytes = selectedBytes
            if (bytes != null) {
                foodViewModel.analyser(bytes, selectedFileName)
            } else {
                galleryLauncher.launch("image/*")
            }
        }

        foodViewModel.state.observe(viewLifecycleOwner) { state ->
            when (state) {
                is FoodAnalysisUiState.Idle -> {
                    if (selectedBitmap == null) showView(pickState) else showView(readyState)
                }
                is FoodAnalysisUiState.Analyzing -> showView(loadingState)
                is FoodAnalysisUiState.Result -> {
                    bindResult(state)
                    // Badge "enregistré dans l'historique"
                    view.findViewById<TextView>(R.id.analyzeSavedBadge).visibility =
                        if (state.savedToHistory) View.VISIBLE else View.GONE
                    showView(resultState)
                }
                is FoodAnalysisUiState.Error -> {
                    view.findViewById<TextView>(R.id.analyzeErrorMessage).text = state.message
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
    //  SÉLECTION & PRÉPARATION DE L'IMAGE (compression < 5 Mo)
    // ------------------------------------------------------------------

    private fun chargerImage(uri: Uri) {
        try {
            requireContext().contentResolver.openInputStream(uri)?.use { input ->
                // 1) Lecture des dimensions seules
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeStream(input, null, options)
                if (options.outWidth <= 0 || options.outHeight <= 0) return

                // 2) Décodage réduit (côté max ~1600 px)
                val cible = 1600
                var sample = 1
                var maxCote = maxOf(options.outWidth, options.outHeight)
                while (maxCote / (sample * 2) >= cible) sample *= 2
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sample }
                val bitmap = requireContext().contentResolver
                    .openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOptions) }
                    ?: return

                var bmp = bitmap
                // 3) Redimensionnement complémentaire si toujours trop grand
                val coteActuel = maxOf(bmp.width, bmp.height)
                if (coteActuel > cible) {
                    val ratio = cible.toFloat() / coteActuel
                    bmp = Bitmap.createScaledBitmap(
                        bmp,
                        (bmp.width * ratio).toInt().coerceAtLeast(1),
                        (bmp.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                }

                // 4) Compression JPEG progressive tant que > 4,5 Mo
                var qualite = 87
                val maxBytes = 4_500_000L
                val sortie = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, qualite, sortie)
                while (sortie.size() > maxBytes && qualite > 30) {
                    qualite -= 10
                    sortie.reset()
                    bmp.compress(Bitmap.CompressFormat.JPEG, qualite, sortie)
                }

                selectedBitmap = bmp
                selectedBytes = sortie.toByteArray()
                selectedFileName = extraireNomFichier(uri)

                afficherApercu(bmp)
                view?.findViewById<TextView>(R.id.analyzeReadyInfo)?.text =
                    "${selectedFileName} · ${fmtTaille(selectedBytes?.size ?: 0)}"
                showView(readyState)
            }
        } catch (e: Exception) {
            Toast.makeText(
                requireContext(),
                "Impossible de charger cette image. Essayez une autre photo.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun extraireNomFichier(uri: Uri): String {
        val lastSegment = uri.lastPathSegment ?: return "repas.jpg"
        val ext = if (lastSegment.contains('.')) "" else ".jpg"
        return lastSegment.substringAfterLast('/') + ext
    }

    private fun afficherApercu(bitmap: Bitmap) {
        listOf(
            R.id.analyzeReadyPreview,
            R.id.analyzeLoadingPreview,
            R.id.analyzeResultPreview
        ).forEach { id -> view?.findViewById<ImageView>(id)?.setImageBitmap(bitmap) }
    }

    // ------------------------------------------------------------------
    //  RENDU DU RÉSULTAT
    // ------------------------------------------------------------------

    private fun bindResult(state: FoodAnalysisUiState.Result) {
        val r = state.analysis
        val view = requireView()

        view.findViewById<TextView>(R.id.analyzeMealName).text =
            r.meal_name?.takeIf { it.isNotBlank() } ?: "Repas analysé"
        view.findViewById<TextView>(R.id.analyzeMealDesc).text = r.description.orEmpty()

        val confiance = r.confidence
        view.findViewById<TextView>(R.id.analyzeConfidence).text = when {
            confiance != null -> "Fiabilité estimée : ${(confiance * 100).toInt()} % · Valeurs estimées par IA"
            else -> "Valeurs estimées par IA"
        }

        val t = r.total_nutrition
        view.findViewById<TextView>(R.id.analyzeTotalKcal).text =
            "${fmtNombre(t?.calories)} kcal"
        view.findViewById<TextView>(R.id.analyzeTotalWeight).text =
            "${fmtNombre(r.total_weight_g)} g"
        view.findViewById<TextView>(R.id.analyzeTotalProt).text = "P ${fmtNombre(t?.protein_g)} g"
        view.findViewById<TextView>(R.id.analyzeTotalGluc).text = "G ${fmtNombre(t?.carbs_g)} g"
        view.findViewById<TextView>(R.id.analyzeTotalLip).text = "L ${fmtNombre(t?.fat_g)} g"
        view.findViewById<TextView>(R.id.analyzeTotalFibres).text = "F ${fmtNombre(t?.fiber_g)} g"
        view.findViewById<TextView>(R.id.analyzeTotalDetails).text = listOf(
            "Sucres ${fmtNombre(t?.sugar_g)} g",
            "Gr. saturées ${fmtNombre(t?.saturated_fat_g)} g",
            "Sodium ${fmtNombre(t?.sodium_mg)} mg",
            "Cholestérol ${fmtNombre(t?.cholesterol_mg)} mg"
        ).joinToString(" · ")

        // Cartes des aliments
        val container = view.findViewById<LinearLayout>(R.id.analyzeFoodsContainer)
        container.removeAllViews()
        r.foods.forEach { ajouterCarteAliment(container, it) }

        // Allergènes
        val allergensCard = view.findViewById<LinearLayout>(R.id.analyzeAllergensCard)
        if (r.possible_allergens.isNotEmpty()) {
            allergensCard.visibility = View.VISIBLE
            view.findViewById<TextView>(R.id.analyzeAllergensText).text =
                r.possible_allergens.joinToString(" · ")
        } else {
            allergensCard.visibility = View.GONE
        }

        // Incertitudes
        val uncertaintiesCard = view.findViewById<LinearLayout>(R.id.analyzeUncertaintiesCard)
        if (r.uncertainties.isNotEmpty()) {
            uncertaintiesCard.visibility = View.VISIBLE
            view.findViewById<TextView>(R.id.analyzeUncertaintiesText).text =
                r.uncertainties.joinToString("\n")
        } else {
            uncertaintiesCard.visibility = View.GONE
        }
    }

    private fun ajouterCarteAliment(container: LinearLayout, item: FoodAnalysisItem) {
        val carte = layoutInflater.inflate(R.layout.item_food_analysis, container, false)

        carte.findViewById<TextView>(R.id.faNom).text =
            item.name.ifBlank { "Aliment" }
        carte.findViewById<TextView>(R.id.faPoids).text =
            "≈ ${fmtNombre(item.estimated_weight_g)} g"
        carte.findViewById<TextView>(R.id.faKcal).text =
            "${fmtNombre(item.calories)} kcal"
        carte.findViewById<TextView>(R.id.faProt).text = "P ${fmtNombre(item.protein_g)} g"
        carte.findViewById<TextView>(R.id.faGluc).text = "G ${fmtNombre(item.carbs_g)} g"
        carte.findViewById<TextView>(R.id.faLip).text = "L ${fmtNombre(item.fat_g)} g"
        carte.findViewById<TextView>(R.id.faFibres).text = "F ${fmtNombre(item.fiber_g)} g"
        carte.findViewById<TextView>(R.id.faDetails).text = listOf(
            "Sucres ${fmtNombre(item.sugar_g)} g",
            "Gr. saturées ${fmtNombre(item.saturated_fat_g)} g",
            "Sodium ${fmtNombre(item.sodium_mg)} mg",
            "Cholestérol ${fmtNombre(item.cholesterol_mg)} mg"
        ).joinToString(" · ")

        val cuisson = item.cooking_method?.trim().orEmpty()
        val badge = carte.findViewById<TextView>(R.id.faCooking)
        if (cuisson.isNotEmpty()) {
            badge.visibility = View.VISIBLE
            badge.text = "🔥 ${cuisson.replaceFirstChar { it.uppercase(Locale.FRENCH) }}"
        } else {
            badge.visibility = View.GONE
        }

        container.addView(carte)
    }

    // ------------------------------------------------------------------
    //  HELPERS
    // ------------------------------------------------------------------

    private fun showView(v: View) {
        pickState.visibility = if (v == pickState) View.VISIBLE else View.GONE
        readyState.visibility = if (v == readyState) View.VISIBLE else View.GONE
        loadingState.visibility = if (v == loadingState) View.VISIBLE else View.GONE
        errorState.visibility = if (v == errorState) View.VISIBLE else View.GONE
        resultState.visibility = if (v == resultState) View.VISIBLE else View.GONE
    }

    private fun fmtNombre(d: Double?): String {
        if (d == null) return "--"
        val arrondi = kotlin.math.round(d * 10.0) / 10.0
        return if (arrondi == arrondi.toLong().toDouble()) arrondi.toLong().toString()
        else String.format(Locale.FRENCH, "%.1f", arrondi).replace('.', ',')
    }

    private fun fmtTaille(octets: Int): String {
        val mo = octets / 1_000_000.0
        return if (mo >= 1) String.format(Locale.FRENCH, "%.1f Mo", mo).replace('.', ',')
        else "${octets / 1024} Ko"
    }
}
