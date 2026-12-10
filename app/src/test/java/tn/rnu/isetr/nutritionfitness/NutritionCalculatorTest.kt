package tn.rnu.isetr.nutritionfitness

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.model.BmiCategory
import tn.rnu.isetr.nutritionfitness.model.NutritionCalculator
import java.time.LocalDate

class NutritionCalculatorTest {

    @Test
    fun calculateBmi_and_classify_returnsExpectedCategory() {
        val bmi = NutritionCalculator.calculateBmi(weightKg = 70.0, heightMeters = 1.75)
        assertEquals(22.9, bmi!!, 0.01)
        assertEquals(BmiCategory.NORMAL, NutritionCalculator.classifyBmi(bmi))

        assertEquals(BmiCategory.UNDERWEIGHT, NutritionCalculator.classifyBmi(17.5))
        assertEquals(BmiCategory.OVERWEIGHT, NutritionCalculator.classifyBmi(27.0))
        assertEquals(BmiCategory.OBESE, NutritionCalculator.classifyBmi(32.0))
    }

    @Test
    fun calculateAge_parsesIsoDateSafely() {
        val ref = LocalDate.of(2026, 12, 10)
        assertEquals(26, NutritionCalculator.calculateAge("2000-05-10", ref))
        assertNull(NutritionCalculator.calculateAge("invalid-date", ref))
        assertNull(NutritionCalculator.calculateAge("", ref))
    }

    @Test
    fun calculateDailyPlan_adjustsCaloriesByObjective() {
        val loss = NutritionCalculator.calculateDailyPlan(75.0, 1.75, 25, "HOMME", "perdre_poids")
        val maintain = NutritionCalculator.calculateDailyPlan(75.0, 1.75, 25, "HOMME", "maintenir_masse")
        val gain = NutritionCalculator.calculateDailyPlan(75.0, 1.75, 25, "HOMME", "gagne_poids")

        assertNotNull(loss)
        assertNotNull(maintain)
        assertNotNull(gain)
        assertTrue(loss!!.targetCalories < maintain!!.targetCalories)
        assertTrue(gain!!.targetCalories > maintain.targetCalories)
        assertTrue(loss.proteinGrams > 0 && loss.carbsGrams > 0 && loss.fatGrams > 0)
    }

    @Test
    fun buildHealthSummary_returnsNullWhenPhysicalDataMissing() {
        val incomplete = UserEntity(email = "test@mail.com", poids = 0.0, taille = 1.75)
        assertNull(NutritionCalculator.buildHealthSummary(incomplete))

        val complete = UserEntity(
            email = "test@mail.com",
            dateNaissance = "1998-04-15",
            poids = 70.0,
            taille = 1.75,
            sexe = "HOMME",
            objectif = "maintenir_masse",
            isAuthenticated = true
        )
        val summary = NutritionCalculator.buildHealthSummary(complete)
        assertNotNull(summary)
        assertNotNull(summary!!.nutritionPlan)
    }
}
