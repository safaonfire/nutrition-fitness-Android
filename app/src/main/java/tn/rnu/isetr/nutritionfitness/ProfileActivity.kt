package tn.rnu.isetr.nutritionfitness

import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import tn.rnu.isetr.nutritionfitness.data.NetworkResult
import tn.rnu.isetr.nutritionfitness.data.local.AppDatabase
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient
import tn.rnu.isetr.nutritionfitness.data.repository.AuthRepository
import tn.rnu.isetr.nutritionfitness.data.repository.ProfileRepository
import tn.rnu.isetr.nutritionfitness.ui.ViewModelFactory
import tn.rnu.isetr.nutritionfitness.ui.auth.AuthViewModel
import tn.rnu.isetr.nutritionfitness.ui.profile.ProfileViewModel

class ProfileActivity : AppCompatActivity() {

    private val profileViewModel: ProfileViewModel by viewModels {
        ViewModelFactory {
            val db = AppDatabase.getInstance(applicationContext)
            ProfileViewModel(ProfileRepository(RetrofitClient.api, db.userDao()))
        }
    }

    private val authViewModel: AuthViewModel by viewModels {
        ViewModelFactory {
            AuthViewModel(
                AuthRepository(
                    RetrofitClient.api,
                    AppDatabase.getInstance(applicationContext).userDao()
                )
            )
        }
    }

    private lateinit var nom: EditText
    private lateinit var prenom: EditText
    private lateinit var age: EditText
    private lateinit var weight: EditText
    private lateinit var height: EditText
    private lateinit var sex: Spinner
    private lateinit var goal: Spinner
    private lateinit var status: TextView
    private lateinit var emailInfo: EditText

    private val goals  = listOf("perdre_poids", "gagne_poids", "maintenir_masse", "ameliorer_condition")
    private val labels = listOf("Perdre du poids", "Prendre de la masse", "Maintenir le poids", "Améliorer ma condition")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        nom       = findViewById(R.id.nomInput)
        prenom    = findViewById(R.id.prenomInput)
        age       = findViewById(R.id.ageInput)
        weight    = findViewById(R.id.weightInput)
        height    = findViewById(R.id.heightInput)
        sex       = findViewById(R.id.sexSpinner)
        goal      = findViewById(R.id.goalSpinner)
        status    = findViewById(R.id.statusText)
        emailInfo = findViewById(R.id.emailInfo)

        sex.adapter  = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("HOMME", "FEMME"))
        goal.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)

        emailInfo.isFocusable = false
        emailInfo.isClickable = false

        // ── Observe profile load ──────────────────────────────────────────────
        profileViewModel.profileState.observe(this) { result ->
            when (result) {
                is NetworkResult.Loading -> {
                    status.text = "Chargement…"
                    status.setTextColor(getColor(R.color.text_muted))
                }
                is NetworkResult.Success -> {
                    status.text = ""
                    populateFields(result.data)
                }
                is NetworkResult.Error -> {
                    status.text = result.message
                    status.setTextColor(getColor(R.color.error_red))
                }
            }
        }

        // ── Observe profile update ────────────────────────────────────────────
        profileViewModel.updateState.observe(this) { result ->
            when (result) {
                is NetworkResult.Loading -> {
                    status.text = "Enregistrement…"
                    status.setTextColor(getColor(R.color.text_muted))
                }
                is NetworkResult.Success -> {
                    status.text = "Profil enregistré avec succès."
                    status.setTextColor(getColor(R.color.green_dark))
                    // Re-load from cache to sync displayed values
                    profileViewModel.loadProfile()
                }
                is NetworkResult.Error -> {
                    val msg = result.message
                    status.text = if (msg.contains("Objectif invalide", ignoreCase = true)) {
                        "Enregistrement impossible : incompatibilité d'objectif dans le backend."
                    } else msg
                    status.setTextColor(getColor(R.color.error_red))
                }
            }
        }

        // ── Observe delete account ────────────────────────────────────────────
        profileViewModel.deleteState.observe(this) { result ->
            when (result) {
                is NetworkResult.Success -> {
                    startActivity(
                        Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    finish()
                }
                is NetworkResult.Error -> {
                    status.text = result.message
                    status.setTextColor(getColor(R.color.error_red))
                }
                else -> {}
            }
        }

        // ── Observe logout ────────────────────────────────────────────────────
        authViewModel.logoutState.observe(this) { result ->
            when (result) {
                is NetworkResult.Success,
                is NetworkResult.Error -> {
                    // Always navigate back to login (session cleared in repo)
                    startActivity(
                        Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    finish()
                }
                else -> {}
            }
        }

        // ── Buttons ───────────────────────────────────────────────────────────
        val saveAction = { saveProfile() }
        findViewById<Button>(R.id.saveButton).setOnClickListener { saveAction() }
        findViewById<Button>(R.id.savePhysicalButton).setOnClickListener { saveAction() }
        findViewById<Button>(R.id.saveGoalButton).setOnClickListener { saveAction() }

        findViewById<Button>(R.id.resetPasswordButton).setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }

        findViewById<Button>(R.id.logoutButton).setOnClickListener {
            authViewModel.logout()
        }

        // ── Load profile on start ─────────────────────────────────────────────
        profileViewModel.loadProfile()
    }

    private fun populateFields(user: UserEntity) {
        nom.setText(user.nom)
        prenom.setText(user.prenom)
        age.setText(user.age)
        weight.setText(user.poids)
        height.setText(user.taille)
        emailInfo.setText(user.email)
        sex.setSelection(if (user.sexe.equals("FEMME", ignoreCase = true)) 1 else 0)
        val goalIndex = goals.indexOf(user.objectif).coerceAtLeast(0)
        goal.setSelection(goalIndex)
    }

    private fun saveProfile() {
        val nomVal    = nom.text.toString().trim()
        val prenomVal = prenom.text.toString().trim()
        val ageVal    = age.text.toString().trim().toIntOrNull()
        val poidsVal  = weight.text.toString().trim().toDoubleOrNull()
        val tailleVal = height.text.toString().trim().toDoubleOrNull()

        // ── Validation ────────────────────────────────────────────────────────
        when {
            nomVal.isBlank() || prenomVal.isBlank() -> {
                showError("Nom et prénom sont obligatoires.")
                return
            }
            ageVal == null || ageVal !in 18..100 -> {
                showError("Âge invalide (18–100).")
                return
            }
            poidsVal == null || poidsVal !in 20.0..350.0 -> {
                showError("Poids invalide (20–350 kg).")
                return
            }
            tailleVal == null || tailleVal !in 0.80..2.50 -> {
                showError("Taille invalide (0.80–2.50 m).")
                return
            }
        }

        profileViewModel.updateProfile(
            nom      = nomVal,
            prenom   = prenomVal,
            age      = ageVal!!,
            poids    = poidsVal!!,
            taille   = tailleVal!!,
            sexe     = sex.selectedItem.toString(),
            objectif = goals[goal.selectedItemPosition]
        )
    }

    private fun showError(msg: String) {
        status.text = msg
        status.setTextColor(getColor(R.color.error_red))
    }
}
