package tn.rnu.isetr.nutritionfitness.data.repository

import tn.rnu.isetr.nutritionfitness.data.local.UserEntity

/**
 * Business-logic repository for nutrition calculations.
 * All computations are deterministic and based on the user's profile,
 * so no network or Room calls are needed here.
 */
class NutritionRepository {

    companion object {
        const val WATER_GOAL_GLASSES = 8
        const val CALORIES_PER_GLASS = 0  // water has no calories
    }

    /**
     * Harris-Benedict BMR formula (revised by Mifflin-St Jeor).
     * Returns daily calorie maintenance estimate in kcal.
     *
     * Mifflin-St Jeor:
     *   Men   : (10 × weight_kg) + (6.25 × height_cm) − (5 × age) + 5
     *   Women : (10 × weight_kg) + (6.25 × height_cm) − (5 × age) − 161
     */
    fun calculateDailyCalories(user: UserEntity): Int {
        val weight = user.poids.toDoubleOrNull() ?: return 2000
        val height = user.taille.toDoubleOrNull() ?: return 2000
        val age    = user.age.toIntOrNull() ?: return 2000
        val heightCm = if (height < 3.0) height * 100 else height  // support m or cm

        val bmr = if (user.sexe.equals("FEMME", ignoreCase = true)) {
            (10 * weight) + (6.25 * heightCm) - (5 * age) - 161
        } else {
            (10 * weight) + (6.25 * heightCm) - (5 * age) + 5
        }

        // Activity multiplier based on objective
        val multiplier = when (user.objectif.lowercase()) {
            "perdre_poids"       -> 1.2   // sedentary / deficit
            "maintenir_masse"    -> 1.55  // moderate activity
            "gagne_poids"        -> 1.725 // active / surplus
            "ameliorer_condition"-> 1.65
            else                 -> 1.4
        }
        return (bmr * multiplier).toInt()
    }

    /**
     * Macro breakdown based on objective.
     * Returns Triple(carbsG, proteinG, fatG) for the daily calorie target.
     */
    fun calculateMacros(user: UserEntity): Triple<Int, Int, Int> {
        val totalKcal = calculateDailyCalories(user).toDouble()

        // Macro ratios by objective
        val (carbRatio, proteinRatio, fatRatio) = when (user.objectif.lowercase()) {
            "perdre_poids"        -> Triple(0.40, 0.35, 0.25)
            "gagne_poids"         -> Triple(0.50, 0.30, 0.20)
            "maintenir_masse"     -> Triple(0.45, 0.30, 0.25)
            "ameliorer_condition" -> Triple(0.45, 0.35, 0.20)
            else                  -> Triple(0.45, 0.30, 0.25)
        }

        val carbsG   = (totalKcal * carbRatio   / 4).toInt()   // 4 kcal/g
        val proteinG = (totalKcal * proteinRatio / 4).toInt()   // 4 kcal/g
        val fatG     = (totalKcal * fatRatio     / 9).toInt()   // 9 kcal/g

        return Triple(carbsG, proteinG, fatG)
    }

    /**
     * BMI calculation.
     * Returns Pair(bmiValue, categoryLabel).
     */
    fun calculateBmi(user: UserEntity): Pair<Double, String> {
        val weight = user.poids.toDoubleOrNull() ?: return Pair(0.0, "—")
        val height = user.taille.toDoubleOrNull() ?: return Pair(0.0, "—")
        val heightM = if (height > 3.0) height / 100 else height

        if (heightM <= 0) return Pair(0.0, "—")
        val bmi = weight / (heightM * heightM)

        val category = when {
            bmi < 18.5 -> "Insuffisance pondérale"
            bmi < 25.0 -> "Poids normal"
            bmi < 30.0 -> "Surpoids"
            else       -> "Obésité"
        }
        return Pair(bmi, category)
    }

    /**
     * Recommended daily water intake in glasses (250 ml each) based on weight.
     * General rule: 35 ml per kg of body weight.
     */
    fun calculateWaterGoal(user: UserEntity): Int {
        val weight = user.poids.toDoubleOrNull() ?: return WATER_GOAL_GLASSES
        val mlPerDay = weight * 35
        return maxOf(WATER_GOAL_GLASSES, (mlPerDay / 250).toInt())
    }

    /**
     * Returns a motivational tip string based on the user's objective.
     */
    fun getDailyTip(objectif: String): String = when (objectif.lowercase()) {
        "perdre_poids"        -> "💡 Privilégiez les protéines à chaque repas pour préserver votre masse musculaire."
        "gagne_poids"         -> "💡 Mangez en surplus calorique et effectuez des exercices de résistance 3×/semaine."
        "maintenir_masse"     -> "💡 Équilibrez vos macros et maintenez une activité physique régulière."
        "ameliorer_condition" -> "💡 L'endurance cardio combinée à la musculation accélère l'amélioration de votre condition."
        else                  -> "💡 Restez hydraté et respectez vos objectifs quotidiens !"
    }
}
