package tn.rnu.isetr.nutritionfitness.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.local.ScanRepasEntity
import tn.rnu.isetr.nutritionfitness.data.remote.FoodAnalysisItem
import tn.rnu.isetr.nutritionfitness.viewmodel.ScanHistoryViewModel
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Historique local des scans IA : liste (vignette, plat, date, totaux),
 * clic → fiche détail avec l'image, la description complète, la date du scan
 * et la liste détaillée des aliments.
 */
class ScanHistoryFragment : Fragment() {

    private val scanViewModel: ScanHistoryViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_scan_history, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        scanViewModel.scans.observe(viewLifecycleOwner) { scans ->
            bindList(scans)
        }
    }

    private fun bindList(scans: List<ScanRepasEntity>) {
        val container = requireView().findViewById<LinearLayout>(R.id.shListContainer)
        val empty = requireView().findViewById<View>(R.id.shEmptyState)
        container.removeAllViews()
        empty.visibility = if (scans.isEmpty()) View.VISIBLE else View.GONE

        scans.forEach { scan ->
            val carte = layoutInflater.inflate(R.layout.item_scan_history, container, false)

            val thumb = carte.findViewById<ImageView>(R.id.shThumb)
            scanViewModel.fichierImage(scan)?.let { fichier ->
                decoderBitmap(fichier, 220)?.let { thumb.setImageBitmap(it) }
            }

            carte.findViewById<TextView>(R.id.shNom).text = scan.mealName
            carte.findViewById<TextView>(R.id.shDate).text = formaterDateScan(scan.scanDateIso)
            carte.findViewById<TextView>(R.id.shMacros).text =
                "${fmt(scan.kcal)} kcal · ${fmt(scan.weightG)} g · " +
                "P ${fmt(scan.proteinG)} · G ${fmt(scan.carbsG)} · L ${fmt(scan.fatG)}"

            carte.setOnClickListener { afficherDetail(scan) }
            carte.findViewById<ImageView>(R.id.shDelete).setOnClickListener {
                scanViewModel.supprimer(scan)
            }

            container.addView(carte)
        }
    }

    // ------------------------------------------------------------------
    //  FICHE DÉTAIL D'UN SCAN
    // ------------------------------------------------------------------

    private fun afficherDetail(scan: ScanRepasEntity) {
        val vue = layoutInflater.inflate(R.layout.dialog_scan_detail, null)
        val dialog = AlertDialog.Builder(requireContext()).setView(vue).create()

        scanViewModel.fichierImage(scan)?.let { fichier ->
            decoderBitmap(fichier, 900)?.let { bmp ->
                vue.findViewById<ImageView>(R.id.sdImage).setImageBitmap(bmp)
            }
        }

        vue.findViewById<TextView>(R.id.sdNom).text = scan.mealName
        vue.findViewById<TextView>(R.id.sdDate).text =
            "Scanné le ${formaterDateScan(scan.scanDateIso)}"
        vue.findViewById<TextView>(R.id.sdTotaux).text =
            "${fmt(scan.kcal)} kcal · ${fmt(scan.weightG)} g\n" +
            "Protéines ${fmt(scan.proteinG)} g · Glucides ${fmt(scan.carbsG)} g · " +
            "Lipides ${fmt(scan.fatG)} g · Fibres ${fmt(scan.fiberG)} g"
        vue.findViewById<TextView>(R.id.sdDescription).text =
            scan.description.ifBlank { "Aucune description enregistrée pour ce scan." }

        val foodsContainer = vue.findViewById<LinearLayout>(R.id.sdFoodsContainer)
        val detail = scanViewModel.detail(scan)
        val foods = detail?.foods.orEmpty()
        if (foods.isEmpty()) {
            foodsContainer.addView(TextView(requireContext()).apply {
                text = "Composition détaillée non disponible."
                textSize = 13f
                setTextColor(0xFF6B7280.toInt())
            })
        } else {
            foods.forEach { ajouterCarteAliment(foodsContainer, it) }
        }

        vue.findViewById<Button>(R.id.sdCloseBtn).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    /** Mêmes cartes que l'écran de résultat du scan (cohérence visuelle). */
    private fun ajouterCarteAliment(container: LinearLayout, item: FoodAnalysisItem) {
        val carte = layoutInflater.inflate(R.layout.item_food_analysis, container, false)

        carte.findViewById<TextView>(R.id.faNom).text = item.name.ifBlank { "Aliment" }
        carte.findViewById<TextView>(R.id.faPoids).text = "≈ ${fmtNullable(item.estimated_weight_g)} g"
        carte.findViewById<TextView>(R.id.faKcal).text = "${fmtNullable(item.calories)} kcal"
        carte.findViewById<TextView>(R.id.faProt).text = "P ${fmtNullable(item.protein_g)} g"
        carte.findViewById<TextView>(R.id.faGluc).text = "G ${fmtNullable(item.carbs_g)} g"
        carte.findViewById<TextView>(R.id.faLip).text = "L ${fmtNullable(item.fat_g)} g"
        carte.findViewById<TextView>(R.id.faFibres).text = "F ${fmtNullable(item.fiber_g)} g"
        carte.findViewById<TextView>(R.id.faDetails).text = listOf(
            "Sucres ${fmtNullable(item.sugar_g)} g",
            "Gr. saturées ${fmtNullable(item.saturated_fat_g)} g",
            "Sodium ${fmtNullable(item.sodium_mg)} mg",
            "Cholestérol ${fmtNullable(item.cholesterol_mg)} mg"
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

    private fun decoderBitmap(fichier: File, ciblePx: Int): Bitmap? {
        return try {
            val bornes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(fichier.absolutePath, bornes)
            var sample = 1
            while (maxOf(bornes.outWidth, bornes.outHeight) / (sample * 2) >= ciblePx) sample *= 2
            BitmapFactory.decodeFile(
                fichier.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun formaterDateScan(iso: String): String {
        return try {
            val ldt = LocalDateTime.parse(iso)
            val date = ldt.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH))
            val heure = ldt.format(DateTimeFormatter.ofPattern("HH:mm"))
            "$date · $heure"
        } catch (_: Exception) {
            iso
        }
    }

    private fun fmt(d: Double): String {
        val arrondi = kotlin.math.round(d * 10.0) / 10.0
        return if (arrondi == arrondi.toLong().toDouble()) arrondi.toLong().toString()
        else String.format(Locale.FRENCH, "%.1f", arrondi).replace('.', ',')
    }

    private fun fmtNullable(d: Double?): String =
        if (d == null) "--" else fmt(d)
}
