package tn.rnu.isetr.nutritionfitness

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import tn.rnu.isetr.nutritionfitness.data.local.AppDatabase
import tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient
import tn.rnu.isetr.nutritionfitness.data.repository.NutritionRepository
import tn.rnu.isetr.nutritionfitness.data.repository.ProfileRepository
import tn.rnu.isetr.nutritionfitness.ui.ViewModelFactory
import tn.rnu.isetr.nutritionfitness.ui.home.HomeViewModel

class HomeActivity : AppCompatActivity() {

    private val homeViewModel: HomeViewModel by viewModels {
        ViewModelFactory {
            val db = AppDatabase.getInstance(applicationContext)
            HomeViewModel(
                ProfileRepository(RetrofitClient.api, db.userDao()),
                NutritionRepository()
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // ── Views ─────────────────────────────────────────────────────────────
        val greetingText       = findViewById<TextView>(R.id.greetingText)
        val caloriesConsumed   = findViewById<TextView>(R.id.caloriesConsumed)
        val caloriesGoal       = findViewById<TextView>(R.id.caloriesGoal)
        val caloriesRemaining  = findViewById<TextView>(R.id.caloriesRemaining)
        val waterText          = findViewById<TextView>(R.id.waterText)
        val waterProgress      = findViewById<View>(R.id.waterProgress)
        val waterAddButton     = findViewById<Button>(R.id.waterAddButton)
        val waterMinusButton   = findViewById<Button>(R.id.waterMinusButton)
        val goToProfileButton  = findViewById<Button>(R.id.goToProfileButton)
        val goalInfoButton     = findViewById<Button>(R.id.goalInfoButton)

        // ── Observe greeting ──────────────────────────────────────────────────
        homeViewModel.greeting.observe(this) { greeting ->
            greetingText.text = greeting
        }

        // ── Observe calorie goal ──────────────────────────────────────────────
        homeViewModel.calorieGoal.observe(this) { goal ->
            caloriesGoal.text = "$goal kcal"
        }

        // ── Observe calories consumed ─────────────────────────────────────────
        homeViewModel.caloriesConsumed.observe(this) { consumed ->
            caloriesConsumed.text = consumed.toString()
        }

        // ── Observe remaining ─────────────────────────────────────────────────
        homeViewModel.caloriesRemaining.observe(this) { remaining ->
            caloriesRemaining.text = "$remaining kcal"
        }

        // ── Observe macros — update the 3 small tiles ─────────────────────────
        homeViewModel.macros.observe(this) { (carbs, protein, fat) ->
            // The macro tiles are static TextViews in the layout; find them by their
            // position inside the macros row LinearLayout.
            // We use tag-less positional lookup since the layout has no IDs on these.
            updateMacroTiles(carbs, protein, fat)
        }

        // ── Observe water ─────────────────────────────────────────────────────
        homeViewModel.waterCount.observe(this) { count ->
            val goal = homeViewModel.waterGoal.value ?: 8
            waterText.text = "$count / $goal verres"
            // Update progress bar width proportionally
            waterProgress.post {
                val parent = (waterProgress.parent as View)
                val ratio = if (goal > 0) count.toFloat() / goal else 0f
                val params = waterProgress.layoutParams
                params.width = (parent.width * ratio.coerceIn(0f, 1f)).toInt()
                waterProgress.layoutParams = params
            }
        }

        homeViewModel.waterGoal.observe(this) { goal ->
            val count = homeViewModel.waterCount.value ?: 0
            waterText.text = "$count / $goal verres"
        }

        // ── Observe daily tip — show on goalInfoButton ─────────────────────────
        homeViewModel.dailyTip.observe(this) { tip ->
            goalInfoButton.text = tip
        }

        // ── Observe BMI — show as subtitle under greeting ─────────────────────
        homeViewModel.bmi.observe(this) { (value, category) ->
            if (value > 0) {
                val bmiFormatted = String.format("%.1f", value)
                // Reuse the subtitle TextView (static "Bienvenue sur NutriFit")
                // We find it by looking in the header layer.
                // The layout has it as a plain static TextView — we update it here.
                val subtitleView = findBienvenuTextView()
                subtitleView?.text = "IMC : $bmiFormatted — $category"
            }
        }

        // ── Buttons ───────────────────────────────────────────────────────────
        waterAddButton.setOnClickListener   { homeViewModel.addWater() }
        waterMinusButton.setOnClickListener { homeViewModel.removeWater() }

        goToProfileButton.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        goalInfoButton.setOnClickListener {
            // tip already on the button text; nothing extra needed
        }
    }

    /** Updates the glucides / protéines / lipides values in the macro row. */
    private fun updateMacroTiles(carbs: Int, protein: Int, fat: Int) {
        // The macro tiles have no IDs in the layout. We find them by traversing the
        // known hierarchy: activity root → scroll → LinearLayout → first card →
        // inner LinearLayout → macros row (last LinearLayout) → 3 children → first TextView.
        // Because this is fragile, we add IDs to the layout in the companion layout update.
        // For now use the safe fallback tag lookup.
        val glucidesVal  = findViewById<TextView>(R.id.macroGlucidesValue)
        val proteinesVal = findViewById<TextView>(R.id.macroProteinesValue)
        val lipidesVal   = findViewById<TextView>(R.id.macroLipidesValue)

        glucidesVal?.text  = "$carbs g"
        proteinesVal?.text = "$protein g"
        lipidesVal?.text   = "$fat g"
    }

    /** Finds the static subtitle TextView in the header layer. */
    private fun findBienvenuTextView(): TextView? =
        try { findViewById(R.id.homeSubtitleText) } catch (_: Exception) { null }
}
