package tn.rnu.isetr.nutritionfitness.model

import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import java.time.LocalDate
import java.time.Period
import kotlin.math.roundToInt

enum class BmiCategory(val label: String, val advice: String, val colorHex: Int) {
    UNDERWEIGHT("Insuffisance pondérale", "Privilégiez un apport calorique progressif et riche en nutriments.", 0xFF0277BD.toInt()),
    NORMAL("Poids normal", "Votre IMC est dans la zone optimale. Maintenez vos bonnes habitudes !", 0xFF2E7D32.toInt()),
    OVERWEIGHT("Surpoids", "Un léger déficit calorique et une activité régulière vous aideront.", 0xFFEF6C00.toInt()),
    OBESE("Obésité", "Visez des objectifs progressifs avec un suivi nutritionnel adapté.", 0xFFB3261E.toInt())
}

data class DailyNutritionPlan(
    val bmrKcal: Int,
    val tdeeKcal: Int,
    val targetCalories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int,
    val waterMl: Int
)

data class HealthSummary(
    val ageYears: Int?,
    val bmi: Double,
    val bmiCategory: BmiCategory,
    val idealMinKg: Double,
    val idealMaxKg: Double,
    val nutritionPlan: DailyNutritionPlan?
)

data class HealthTip(
    val id: Int,
    val title: String,
    val description: String,
    val category: String,      // "Nutrition", "Entraînement", "Hydratation", "Récupération"
    val objectiveCode: String  // "ALL", "perdre_poids", "gagne_poids", "maintenir_masse", "ameliorer_condition"
)

object NutritionCalculator {

    fun calculateAge(dateNaissanceIso: String, today: LocalDate = LocalDate.now()): Int? {
        if (dateNaissanceIso.isBlank()) return null
        return try {
            val birth = LocalDate.parse(dateNaissanceIso.trim())
            val years = Period.between(birth, today).years
            if (years in 5..120) years else null
        } catch (_: Exception) {
            null
        }
    }

    fun calculateBmi(weightKg: Double, heightMeters: Double): Double? {
        if (weightKg <= 0.0 || heightMeters <= 0.3) return null
        val raw = weightKg / (heightMeters * heightMeters)
        return (raw * 10.0).roundToInt() / 10.0
    }

    fun classifyBmi(bmi: Double): BmiCategory = when {
        bmi < 18.5 -> BmiCategory.UNDERWEIGHT
        bmi < 25.0 -> BmiCategory.NORMAL
        bmi < 30.0 -> BmiCategory.OVERWEIGHT
        else -> BmiCategory.OBESE
    }

    fun idealWeightRange(heightMeters: Double): Pair<Double, Double>? {
        if (heightMeters <= 0.3) return null
        val h2 = heightMeters * heightMeters
        val min = (18.5 * h2 * 10.0).roundToInt() / 10.0
        val max = (24.9 * h2 * 10.0).roundToInt() / 10.0
        return min to max
    }

    /**
     * Équation de Mifflin-St Jeor pour le métabolisme de base (BMR).
     */
    fun calculateBmr(weightKg: Double, heightMeters: Double, ageYears: Int, sex: String): Double? {
        if (weightKg <= 0.0 || heightMeters <= 0.3 || ageYears <= 0) return null
        val heightCm = heightMeters * 100.0
        val sexOffset = if (sex.equals("FEMME", ignoreCase = true)) -161.0 else 5.0
        return (10.0 * weightKg) + (6.25 * heightCm) - (5.0 * ageYears) + sexOffset
    }

    fun calculateDailyPlan(
        weightKg: Double,
        heightMeters: Double,
        ageYears: Int,
        sex: String,
        objectiveCode: String,
        activityFactor: Double = 1.45
    ): DailyNutritionPlan? {
        val bmr = calculateBmr(weightKg, heightMeters, ageYears, sex) ?: return null
        val bmrKcal = bmr.roundToInt()
        val tdee = (bmr * activityFactor).roundToInt()

        val targetCalories = when (objectiveCode) {
            "perdre_poids" -> (tdee - 450).coerceAtLeast(1200)
            "gagne_poids" -> tdee + 350
            "ameliorer_condition" -> tdee + 100
            else -> tdee
        }

        val (pRatio, cRatio, fRatio) = when (objectiveCode) {
            "perdre_poids" -> Triple(0.30, 0.40, 0.30)
            "gagne_poids" -> Triple(0.25, 0.50, 0.25)
            "ameliorer_condition" -> Triple(0.25, 0.50, 0.25)
            else -> Triple(0.25, 0.45, 0.30)
        }

        val proteinGrams = ((targetCalories * pRatio) / 4.0).roundToInt()
        val carbsGrams = ((targetCalories * cRatio) / 4.0).roundToInt()
        val fatGrams = ((targetCalories * fRatio) / 9.0).roundToInt()
        val waterMl = (weightKg * 35.0).roundToInt().coerceAtLeast(1500)

        return DailyNutritionPlan(
            bmrKcal = bmrKcal,
            tdeeKcal = tdee,
            targetCalories = targetCalories,
            proteinGrams = proteinGrams,
            carbsGrams = carbsGrams,
            fatGrams = fatGrams,
            waterMl = waterMl
        )
    }

    fun buildHealthSummary(user: UserEntity): HealthSummary? {
        val bmi = calculateBmi(user.poids, user.taille) ?: return null
        val ideal = idealWeightRange(user.taille) ?: return null
        val age = calculateAge(user.dateNaissance)
        val plan = if (age != null) {
            calculateDailyPlan(user.poids, user.taille, age, user.sexe, user.objectif)
        } else {
            null
        }
        return HealthSummary(
            ageYears = age,
            bmi = bmi,
            bmiCategory = classifyBmi(bmi),
            idealMinKg = ideal.first,
            idealMaxKg = ideal.second,
            nutritionPlan = plan
        )
    }

    fun defaultRecommendations(): List<HealthTip> = listOf(
        HealthTip(1, "Déficit modéré & protéines", "Visez 1,6 à 2 g de protéines/kg pour préserver votre masse musculaire tout en perdant du poids.", "Nutrition", "perdre_poids"),
        HealthTip(2, "Cardio Zone 2", "Marchez ou courez à allure modérée 30 à 45 min, 3 fois par semaine, pour optimiser la dépense lipidique.", "Entraînement", "perdre_poids"),
        HealthTip(3, "Surplus maîtrisé", "Ajoutez +350 kcal/jour avec des glucides complexes (riz, avoine, patate douce) autour des séances.", "Nutrition", "gagne_poids"),
        HealthTip(4, "Surcharge progressive", "Augmentez graduellement les charges ou répétitions sur les mouvements polyarticulaires.", "Entraînement", "gagne_poids"),
        HealthTip(5, "Équilibre alimentaire", "Composez chaque repas avec 1/2 légumes, 1/4 protéines maigres et 1/4 féculents complets.", "Nutrition", "maintenir_masse"),
        HealthTip(6, "Régularité hebdomadaire", "Combinez 2 séances de renforcement et 2 séances cardio pour maintenir votre composition corporelle.", "Entraînement", "maintenir_masse"),
        HealthTip(7, "Endurance & mobilité", "Alternez séances HIIT courtes et renforcement fonctionnel pour booster votre VO2max.", "Entraînement", "ameliorer_condition"),
        HealthTip(8, "Hydratation fractionnée", "Buvez régulièrement 250 ml d'eau toutes les 2 heures plutôt que de grandes quantités d'un coup.", "Hydratation", "ALL"),
        HealthTip(9, "Sommeil réparateur", "Dormez 7 à 9 heures par nuit : la récupération hormonale conditionne vos progrès.", "Récupération", "ALL"),
        HealthTip(10, "Fibres & micronutriments", "Consommez au moins 400 g de fruits et légumes par jour pour soutenir votre énergie et digestion.", "Nutrition", "ALL")
    )
}
