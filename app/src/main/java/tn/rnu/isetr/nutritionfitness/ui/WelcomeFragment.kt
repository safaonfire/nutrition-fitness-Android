package tn.rnu.isetr.nutritionfitness.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import tn.rnu.isetr.nutritionfitness.HomeActivity
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.viewmodel.HealthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.ProfileViewModel

class WelcomeFragment : Fragment() {

    private val profileViewModel: ProfileViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
    private val healthViewModel: HealthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.view_home_welcome, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val welcomeText = view.findViewById<TextView>(R.id.welcomeText)
        val objectifBadge = view.findViewById<TextView>(R.id.welcomeObjectifBadge)
        val openPlanBtn = view.findViewById<Button>(R.id.welcomeOpenPlanBtn)
        val scanFoodBtn = view.findViewById<Button>(R.id.welcomeScanFoodBtn)
        val scanHistoryBtn = view.findViewById<Button>(R.id.welcomeScanHistoryBtn)
        val summaryCard = view.findViewById<LinearLayout>(R.id.welcomeSummaryCard)
        val bmiText = view.findViewById<TextView>(R.id.welcomeBmiText)
        val bmiBadge = view.findViewById<TextView>(R.id.welcomeBmiBadge)
        val caloriesText = view.findViewById<TextView>(R.id.welcomeCaloriesText)
        val macrosText = view.findViewById<TextView>(R.id.welcomeMacrosText)
        val openTrackingBtn = view.findViewById<Button>(R.id.welcomeOpenTrackingBtn)

        profileViewModel.profile.observe(viewLifecycleOwner) { user ->
            val firstName = user?.prenom?.ifBlank { user.nom }.orEmpty()
            welcomeText.text = if (firstName.isNotBlank()) "Bonjour, $firstName !" else "Bonjour !"
            val objectifLabel = when (user?.objectif) {
                "perdre_poids" -> "🎯 Perdre du poids"
                "gagne_poids" -> "🎯 Prendre du poids"
                "maintenir_masse" -> "🎯 Maintenir le poids"
                "ameliorer_condition" -> "🎯 Améliorer sa condition"
                null, "" -> null
                else -> "🎯 ${user.objectif}"
            }
            if (objectifLabel != null) {
                objectifBadge.visibility = View.VISIBLE
                objectifBadge.text = objectifLabel
            } else {
                objectifBadge.visibility = View.GONE
            }
        }

        openPlanBtn.setOnClickListener {
            (activity as? HomeActivity)?.navigateToNutritionPlan()
        }

        scanFoodBtn.setOnClickListener {
            (activity as? HomeActivity)?.navigateToAnalyzeFood()
        }

        scanHistoryBtn.setOnClickListener {
            (activity as? HomeActivity)?.navigateToScanHistory()
        }

        healthViewModel.healthSummary.observe(viewLifecycleOwner) { summary ->
            if (summary == null) {
                summaryCard.visibility = View.GONE
            } else {
                summaryCard.visibility = View.VISIBLE
                bmiText.text = "IMC : ${summary.bmi}"
                bmiBadge.text = summary.bmiCategory.label
                bmiBadge.setTextColor(summary.bmiCategory.colorHex)

                val plan = summary.nutritionPlan
                if (plan != null) {
                    caloriesText.text = "Objectif journalier : ${plan.targetCalories} kcal (TDEE : ${plan.tdeeKcal} kcal)"
                    macrosText.text = "Macros : ${plan.proteinGrams}g Protéines · ${plan.carbsGrams}g Glucides · ${plan.fatGrams}g Lipides"
                } else {
                    caloriesText.text = "Poids idéal estimé : ${summary.idealMinKg} – ${summary.idealMaxKg} kg"
                    macrosText.text = "Renseignez votre date de naissance pour calculer vos calories cibles."
                }
            }
        }

        openTrackingBtn.setOnClickListener {
            (activity as? HomeActivity)?.navigateToHealthTracking()
        }
    }
}
