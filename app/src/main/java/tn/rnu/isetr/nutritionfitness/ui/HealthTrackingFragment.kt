package tn.rnu.isetr.nutritionfitness.ui

import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.local.WeightLogEntity
import tn.rnu.isetr.nutritionfitness.dateRule
import tn.rnu.isetr.nutritionfitness.dateToIso
import tn.rnu.isetr.nutritionfitness.doubleRule
import tn.rnu.isetr.nutritionfitness.isoToDisplay
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.validateNow
import tn.rnu.isetr.nutritionfitness.value
import tn.rnu.isetr.nutritionfitness.viewmodel.HealthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.WeightPeriodFilter
import java.time.LocalDate

class HealthTrackingFragment : Fragment() {

    private val healthViewModel: HealthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    private var currentPeriod = WeightPeriodFilter.ALL
    private var currentWeightQuery = ""
    private var currentTipCategory = "Tous"
    private var currentTipQuery = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.view_health_tracking, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val missingProfileText  = view.findViewById<TextView>(R.id.htMissingProfileText)
        val metricsContainer    = view.findViewById<LinearLayout>(R.id.htMetricsContainer)
        val bmiValue            = view.findViewById<TextView>(R.id.htBmiValue)
        val bmiCategory         = view.findViewById<TextView>(R.id.htBmiCategory)
        val bmiAdvice           = view.findViewById<TextView>(R.id.htBmiAdvice)
        val idealWeightText     = view.findViewById<TextView>(R.id.htIdealWeightText)
        val caloriePlanText     = view.findViewById<TextView>(R.id.htCaloriePlanText)
        val macrosText          = view.findViewById<TextView>(R.id.htMacrosText)
        val waterText           = view.findViewById<TextView>(R.id.htWaterText)

        val addWeightBtn        = view.findViewById<Button>(R.id.htAddWeightBtn)
        val deltaText           = view.findViewById<TextView>(R.id.htDeltaText)
        val weightChart         = view.findViewById<WeightChartView>(R.id.htWeightChart)
        val filterAllBtn        = view.findViewById<Button>(R.id.htFilterAllBtn)
        val filter7dBtn         = view.findViewById<Button>(R.id.htFilter7dBtn)
        val filter30dBtn        = view.findViewById<Button>(R.id.htFilter30dBtn)
        val weightSearchInput   = view.findViewById<EditText>(R.id.htWeightSearchInput)
        val emptyLogsText       = view.findViewById<TextView>(R.id.htEmptyLogsText)
        val logsContainer       = view.findViewById<LinearLayout>(R.id.htWeightLogsContainer)

        val tipCategorySpinner  = view.findViewById<Spinner>(R.id.htTipCategorySpinner)
        val tipSearchInput      = view.findViewById<EditText>(R.id.htTipSearchInput)
        val tipsContainer       = view.findViewById<LinearLayout>(R.id.htTipsContainer)

        // ── 1. Observation du Bilan Santé Calculé ───────────────────────────
        healthViewModel.healthSummary.observe(viewLifecycleOwner) { summary ->
            if (summary == null) {
                missingProfileText.visibility = View.VISIBLE
                metricsContainer.visibility = View.GONE
            } else {
                missingProfileText.visibility = View.GONE
                metricsContainer.visibility = View.VISIBLE
                val ageSuffix = summary.ageYears?.let { " · $it ans" } ?: ""
                bmiValue.text = "IMC : ${summary.bmi}$ageSuffix"
                bmiCategory.text = summary.bmiCategory.label
                bmiCategory.setTextColor(summary.bmiCategory.colorHex)
                bmiAdvice.text = summary.bmiCategory.advice
                idealWeightText.text = "Poids santé recommandé : ${summary.idealMinKg} – ${summary.idealMaxKg} kg"

                val plan = summary.nutritionPlan
                if (plan != null) {
                    caloriePlanText.text = "BMR : ${plan.bmrKcal} kcal | Maintien : ${plan.tdeeKcal} kcal | Cible : ${plan.targetCalories} kcal/j"
                    macrosText.text = "Macros/jour : ${plan.proteinGrams}g P · ${plan.carbsGrams}g G · ${plan.fatGrams}g L"
                    waterText.text = "Hydratation recommandée : ${String.format("%.1f", plan.waterMl / 1000.0)} L/jour"
                } else {
                    caloriePlanText.text = "Renseignez votre date de naissance dans Profil physique pour calculer BMR/TDEE."
                    macrosText.text = ""
                    waterText.text = ""
                }
            }
        }

        // ── 2. Journal de poids (CRUD + Graphique + Filtres) ───────────────
        fun updateFilterButtons() {
            val activeBg = 0xFF39795A.toInt()
            val inactiveBg = 0xFFE8F5E9.toInt()
            val activeText = 0xFFFFFFFF.toInt()
            val inactiveText = 0xFF194130.toInt()

            listOf(
                filterAllBtn to WeightPeriodFilter.ALL,
                filter7dBtn to WeightPeriodFilter.LAST_7_DAYS,
                filter30dBtn to WeightPeriodFilter.LAST_30_DAYS
            ).forEach { (btn, period) ->
                val selected = currentPeriod == period
                btn.setBackgroundColor(if (selected) activeBg else inactiveBg)
                btn.setTextColor(if (selected) activeText else inactiveText)
            }
        }
        updateFilterButtons()

        filterAllBtn.setOnClickListener {
            currentPeriod = WeightPeriodFilter.ALL
            updateFilterButtons()
            healthViewModel.setWeightFilter(currentPeriod, currentWeightQuery)
        }
        filter7dBtn.setOnClickListener {
            currentPeriod = WeightPeriodFilter.LAST_7_DAYS
            updateFilterButtons()
            healthViewModel.setWeightFilter(currentPeriod, currentWeightQuery)
        }
        filter30dBtn.setOnClickListener {
            currentPeriod = WeightPeriodFilter.LAST_30_DAYS
            updateFilterButtons()
            healthViewModel.setWeightFilter(currentPeriod, currentWeightQuery)
        }

        weightSearchInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                currentWeightQuery = s?.toString().orEmpty()
                healthViewModel.setWeightFilter(currentPeriod, currentWeightQuery)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        addWeightBtn.setOnClickListener { showWeightDialog(existingLog = null) }

        healthViewModel.filteredWeightLogs.observe(viewLifecycleOwner) { logs ->
            weightChart.setLogs(logs)
            logsContainer.removeAllViews()
            emptyLogsText.visibility = if (logs.isEmpty()) View.VISIBLE else View.GONE

            val inflater = LayoutInflater.from(requireContext())
            for (log in logs) {
                val itemView = inflater.inflate(R.layout.item_weight_log, logsContainer, false)
                itemView.findViewById<TextView>(R.id.itemWeightText).text = "${log.weightKg} kg"
                val notePart = if (log.note.isNotBlank()) " · ${log.note}" else ""
                itemView.findViewById<TextView>(R.id.itemDateNoteText).text = "${isoToDisplay(log.dateIso)}$notePart"
                itemView.findViewById<Button>(R.id.itemEditBtn).setOnClickListener {
                    showWeightDialog(existingLog = log)
                }
                itemView.findViewById<Button>(R.id.itemDeleteBtn).setOnClickListener {
                    confirmDeleteLog(log)
                }
                logsContainer.addView(itemView)
            }
        }

        healthViewModel.weightDeltaKg.observe(viewLifecycleOwner) { delta ->
            deltaText.text = when {
                delta == null -> "Ajoutez au moins 2 pesées sur la période pour calculer la variation."
                delta > 0.0 -> "Évolution sur la période : +$delta kg"
                delta < 0.0 -> "Évolution sur la période : $delta kg"
                else -> "Évolution sur la période : poids stable (0.0 kg)"
            }
        }

        healthViewModel.logActionState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is Resource.Success -> {
                    state.message?.let { Toast.makeText(requireContext(), it, Toast.LENGTH_SHORT).show() }
                    healthViewModel.clearLogActionState()
                }
                is Resource.Error -> {
                    Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                    healthViewModel.clearLogActionState()
                }
                else -> Unit
            }
        }

        // ── 3. Conseils personnalisés filtrables ───────────────────────────
        val categories = listOf("Tous", "Nutrition", "Entraînement", "Hydratation", "Récupération")
        tipCategorySpinner.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, categories)
        tipCategorySpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                currentTipCategory = categories[pos]
                healthViewModel.setTipFilter(currentTipCategory, currentTipQuery)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        tipSearchInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                currentTipQuery = s?.toString().orEmpty()
                healthViewModel.setTipFilter(currentTipCategory, currentTipQuery)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        healthViewModel.filteredTips.observe(viewLifecycleOwner) { tips ->
            tipsContainer.removeAllViews()
            val inflater = LayoutInflater.from(requireContext())
            for (tip in tips) {
                val tipView = inflater.inflate(R.layout.item_health_tip, tipsContainer, false)
                tipView.findViewById<TextView>(R.id.tipTitleText).text = tip.title
                tipView.findViewById<TextView>(R.id.tipBadgeText).text = tip.category
                tipView.findViewById<TextView>(R.id.tipDescText).text = tip.description
                tipsContainer.addView(tipView)
            }
        }
    }

    private fun showWeightDialog(existingLog: WeightLogEntity?) {
        val dlgView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_weight_log, null)
        val weightInput = dlgView.findViewById<EditText>(R.id.dlgWeightInput)
        val dateInput   = dlgView.findViewById<EditText>(R.id.dlgDateInput)
        val noteInput   = dlgView.findViewById<EditText>(R.id.dlgNoteInput)
        val weightErr   = dlgView.findViewById<TextView>(R.id.dlgWeightError)
        val dateErr     = dlgView.findViewById<TextView>(R.id.dlgDateError)

        if (existingLog != null) {
            weightInput.setText(existingLog.weightKg.toString())
            dateInput.setText(isoToDisplay(existingLog.dateIso))
            noteInput.setText(existingLog.note)
        } else {
            dateInput.setText(isoToDisplay(LocalDate.now().toString()))
        }

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(if (existingLog == null) "Nouvelle pesée" else "Modifier la pesée")
            .setView(dlgView)
            .setPositiveButton("Enregistrer", null)
            .setNegativeButton("Annuler", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val valid = weightInput.validateNow(weightErr, doubleRule("Le poids", 20.0, 350.0)) and
                    dateInput.validateNow(dateErr, dateRule("La date", minYear = 2000, minAgeYears = 0))
                if (!valid) return@setOnClickListener

                val w = weightInput.value().toDouble()
                val iso = dateToIso(dateInput.value())
                val note = noteInput.value()

                if (existingLog == null) {
                    healthViewModel.addWeightLog(w, iso, note)
                } else {
                    healthViewModel.updateWeightLog(
                        existingLog.copy(weightKg = w, dateIso = iso, note = note)
                    )
                }
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun confirmDeleteLog(log: WeightLogEntity) {
        AlertDialog.Builder(requireContext())
            .setTitle("Supprimer la pesée")
            .setMessage("Supprimer la pesée de ${log.weightKg} kg du ${isoToDisplay(log.dateIso)} ?")
            .setPositiveButton("Supprimer") { _, _ -> healthViewModel.deleteWeightLog(log) }
            .setNegativeButton("Annuler", null)
            .show()
    }
}
