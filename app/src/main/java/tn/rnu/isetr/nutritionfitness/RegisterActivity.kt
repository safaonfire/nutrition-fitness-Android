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
import tn.rnu.isetr.nutritionfitness.data.remote.RegisterRequest
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel

class RegisterActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var nom: EditText
    private lateinit var prenom: EditText
    private lateinit var email: EditText
    private lateinit var phone: EditText
    private lateinit var password: EditText
    private lateinit var dateNaissance: EditText
    private lateinit var weight: EditText
    private lateinit var height: EditText
    private lateinit var sex: Spinner
    private lateinit var goal: Spinner
    private lateinit var nomError: TextView
    private lateinit var prenomError: TextView
    private lateinit var emailError: TextView
    private lateinit var phoneError: TextView
    private lateinit var passwordError: TextView
    private lateinit var dateError: TextView
    private lateinit var weightError: TextView
    private lateinit var heightError: TextView
    private lateinit var registerButton: Button

    private val goals  = listOf("perdre_poids", "gagne_poids", "maintenir_masse", "ameliorer_condition")
    private val labels = listOf("Perdre du poids", "Prendre de la masse", "Maintenir le poids", "Améliorer ma condition")

    private val authViewModel: AuthViewModel by viewModels {
        (application as NutriFitApplication).viewModelFactory
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        status         = findViewById(R.id.statusText)
        nom            = findViewById(R.id.nomInput)
        prenom         = findViewById(R.id.prenomInput)
        email          = findViewById(R.id.emailInput)
        phone          = findViewById(R.id.phoneInput)
        password       = findViewById(R.id.passwordInput)
        dateNaissance  = findViewById(R.id.ageInput)
        weight         = findViewById(R.id.weightInput)
        height         = findViewById(R.id.heightInput)
        sex            = findViewById(R.id.sexSpinner)
        goal           = findViewById(R.id.goalSpinner)
        nomError       = findViewById(R.id.nomError)
        prenomError    = findViewById(R.id.prenomError)
        emailError     = findViewById(R.id.emailError)
        phoneError     = findViewById(R.id.phoneError)
        passwordError  = findViewById(R.id.passwordError)
        dateError      = findViewById(R.id.ageError)
        weightError    = findViewById(R.id.weightError)
        heightError    = findViewById(R.id.heightError)
        registerButton = findViewById(R.id.registerButton)

        sex.adapter  = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("HOMME", "FEMME"))
        goal.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)

        nom.setupValidation(nomError, requiredRule("Le nom"))
        prenom.setupValidation(prenomError, requiredRule("Le prénom"))
        email.setupValidation(emailError, emailRule())
        phone.setupValidation(phoneError, phoneRule(8))
        password.setupValidation(passwordError, passwordRule())
        dateNaissance.setupValidation(dateError, dateRule())
        weight.setupValidation(weightError, doubleRule("Le poids", 20.0, 400.0))
        height.setupValidation(heightError, doubleRule("La taille", 0.5, 2.5))

        observeRegisterState()

        registerButton.setOnClickListener { register() }
        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
    }

    private fun observeRegisterState() {
        authViewModel.registerState.observe(this) { state ->
            when (state) {
                is Resource.Loading -> {
                    registerButton.isEnabled = false
                    status.setTextColor(0xFF59665D.toInt())
                    status.text = "Création du compte…"
                }
                is Resource.Success -> {
                    registerButton.isEnabled = true
                    status.setTextColor(0xFF2E7D32.toInt())
                    status.text = state.data
                    authViewModel.clearRegisterState()
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                }
                is Resource.Error -> {
                    registerButton.isEnabled = true
                    status.setTextColor(0xFFB3261E.toInt())
                    status.text = state.message
                }
                null -> Unit
            }
        }
    }

    private fun register() {
        val allValid = listOf(
            nom.validateNow(nomError, requiredRule("Le nom")),
            prenom.validateNow(prenomError, requiredRule("Le prénom")),
            email.validateNow(emailError, emailRule()),
            phone.validateNow(phoneError, phoneRule(8)),
            password.validateNow(passwordError, passwordRule()),
            dateNaissance.validateNow(dateError, dateRule()),
            weight.validateNow(weightError, doubleRule("Le poids", 20.0, 400.0)),
            height.validateNow(heightError, doubleRule("La taille", 0.5, 2.5))
        ).all { it }

        if (!allValid) {
            status.setTextColor(0xFFB3261E.toInt())
            status.text = "Veuillez corriger les champs en rouge."
            return
        }

        val request = RegisterRequest(
            nom           = nom.value(),
            prenom        = prenom.value(),
            email         = email.value(),
            numTel        = phone.value(),
            motDePasse    = password.text.toString(),
            dateNaissance = dateToIso(dateNaissance.value()),
            sexe          = sex.selectedItem.toString(),
            objectif      = goals[goal.selectedItemPosition],
            poids         = weight.value().toDouble(),
            taille        = height.value().toDouble()
        )
        authViewModel.register(request)
    }
}
