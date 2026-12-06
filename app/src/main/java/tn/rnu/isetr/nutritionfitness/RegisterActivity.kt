package tn.rnu.isetr.nutritionfitness

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import tn.rnu.isetr.nutritionfitness.data.NetworkResult
import tn.rnu.isetr.nutritionfitness.data.local.AppDatabase
import tn.rnu.isetr.nutritionfitness.data.remote.RegisterRequest
import tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient
import tn.rnu.isetr.nutritionfitness.data.repository.AuthRepository
import tn.rnu.isetr.nutritionfitness.ui.ViewModelFactory
import tn.rnu.isetr.nutritionfitness.ui.auth.AuthViewModel
import java.util.Calendar

class RegisterActivity : AppCompatActivity() {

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

    private lateinit var status: TextView
    private lateinit var nom: EditText
    private lateinit var prenom: EditText
    private lateinit var email: EditText
    private lateinit var phone: EditText
    private lateinit var password: EditText
    private lateinit var age: EditText
    private lateinit var dateNaissance: EditText
    private lateinit var weight: EditText
    private lateinit var height: EditText
    private lateinit var sex: Spinner
    private lateinit var goal: Spinner

    // Stored as "YYYY-MM-DD" for the API, displayed as "JJ/MM/AAAA"
    private var dateNaissanceApi: String = ""

    private val goals  = listOf("perdre_poids", "gagne_poids", "maintenir_masse")
    private val labels = listOf("Perdre du poids", "Prendre de la masse", "Maintenir le poids")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        status        = findViewById(R.id.statusText)
        nom           = findViewById(R.id.nomInput)
        prenom        = findViewById(R.id.prenomInput)
        email         = findViewById(R.id.emailInput)
        phone         = findViewById(R.id.phoneInput)
        password      = findViewById(R.id.passwordInput)
        age           = findViewById(R.id.ageInput)
        dateNaissance = findViewById(R.id.dateNaissanceInput)
        weight        = findViewById(R.id.weightInput)
        height        = findViewById(R.id.heightInput)
        sex           = findViewById(R.id.sexSpinner)
        goal          = findViewById(R.id.goalSpinner)

        sex.adapter  = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("HOMME", "FEMME"))
        goal.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)

        // ── Date picker on tap ────────────────────────────────────────────────
        dateNaissance.isFocusable = false
        dateNaissance.isClickable = true
        dateNaissance.setOnClickListener { showDatePicker() }

        // ── Eye toggle ────────────────────────────────────────────────────────
        var pwVisible = false
        findViewById<ImageButton>(R.id.togglePassword).setOnClickListener {
            pwVisible = !pwVisible
            password.transformationMethod = if (pwVisible)
                HideReturnsTransformationMethod.getInstance()
            else
                PasswordTransformationMethod.getInstance()
            password.setSelection(password.text?.length ?: 0)
        }

        // ── Observe register result ───────────────────────────────────────────
        authViewModel.registerState.observe(this) { result ->
            when (result) {
                is NetworkResult.Loading -> {
                    status.text = "Création du compte…"
                    status.setTextColor(getColor(R.color.text_muted))
                }
                is NetworkResult.Success -> {
                    status.text = "Compte créé avec succès. Veuillez vous connecter."
                    status.setTextColor(getColor(R.color.green_dark))
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                }
                is NetworkResult.Error -> {
                    status.text = result.message
                    status.setTextColor(getColor(R.color.error_red))
                }
            }
        }

        // ── Buttons ───────────────────────────────────────────────────────────
        findViewById<Button>(R.id.registerButton).setOnClickListener { submitRegister() }
        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
        findViewById<TextView>(R.id.loginLink).setOnClickListener { finish() }
    }

    private fun showDatePicker() {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, year, month, day ->
                // Store API format YYYY-MM-DD
                dateNaissanceApi = "%04d-%02d-%02d".format(year, month + 1, day)
                // Display as JJ/MM/AAAA
                dateNaissance.setText("%02d/%02d/%04d".format(day, month + 1, year))
                // Auto-calculate age from birth date
                val today = Calendar.getInstance()
                var calculatedAge = today.get(Calendar.YEAR) - year
                if (today.get(Calendar.DAY_OF_YEAR) <
                    Calendar.getInstance().apply { set(year, month, day) }.get(Calendar.DAY_OF_YEAR)) {
                    calculatedAge--
                }
                age.setText(calculatedAge.toString())
            },
            cal.get(Calendar.YEAR) - 20,  // default: 20 years ago
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun submitRegister() {
        val ageValue    = age.text.toString().trim().toIntOrNull()
        val weightValue = weight.text.toString().trim().toDoubleOrNull()
        val heightValue = height.text.toString().trim().toDoubleOrNull()

        when {
            nom.text.toString().trim().isBlank() ||
            prenom.text.toString().trim().isBlank() ||
            email.text.toString().trim().isBlank() ||
            phone.text.toString().trim().isBlank() ||
            password.text.toString().isBlank() -> {
                showError("Veuillez remplir tous les champs obligatoires.")
                return
            }
            dateNaissanceApi.isBlank() -> {
                showError("La date de naissance est obligatoire.")
                return
            }
            ageValue == null || ageValue !in 10..120 -> {
                showError("Âge invalide (10–120).")
                return
            }
            weightValue == null || weightValue !in 20.0..350.0 -> {
                showError("Poids invalide (20–350 kg).")
                return
            }
            heightValue == null || heightValue !in 0.5..2.5 -> {
                showError("Taille invalide (0.5–2.5 m).")
                return
            }
        }

        val request = RegisterRequest(
            nom            = nom.text.toString().trim(),
            prenom         = prenom.text.toString().trim(),
            email          = email.text.toString().trim(),
            numTel         = phone.text.toString().trim(),
            motDePasse     = password.text.toString(),
            age            = ageValue!!,
            dateNaissance  = dateNaissanceApi,
            sexe           = sex.selectedItem.toString(),
            objectif       = goals[goal.selectedItemPosition],
            poids          = weightValue!!,
            taille         = heightValue!!
        )
        authViewModel.register(request)
    }

    private fun showError(msg: String) {
        status.text = msg
        status.setTextColor(getColor(R.color.error_red))
    }
}
