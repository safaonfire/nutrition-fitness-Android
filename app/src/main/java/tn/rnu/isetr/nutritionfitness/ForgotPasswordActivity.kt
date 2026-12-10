package tn.rnu.isetr.nutritionfitness

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel

class ForgotPasswordActivity : AppCompatActivity() {
    private lateinit var email: EditText
    private lateinit var emailError: TextView
    private lateinit var status: TextView
    private lateinit var sendButton: Button

    private val authViewModel: AuthViewModel by viewModels {
        (application as NutriFitApplication).viewModelFactory
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_forgot_password)

        email      = findViewById(R.id.emailInput)
        emailError = findViewById(R.id.emailError)
        status     = findViewById(R.id.statusText)
        sendButton = findViewById(R.id.sendButton)

        email.setupValidation(emailError, emailRule())

        authViewModel.forgotPasswordState.observe(this) { state ->
            when (state) {
                is Resource.Loading -> {
                    sendButton.isEnabled = false
                    status.setTextColor(0xFF59665D.toInt())
                    status.text = "Envoi en cours…"
                }
                is Resource.Success -> {
                    sendButton.isEnabled = true
                    status.setTextColor(0xFF2E7D32.toInt())
                    status.text = state.data
                    email.text.clear()
                    emailError.applyError(null)
                    authViewModel.clearForgotPasswordState()
                }
                is Resource.Error -> {
                    sendButton.isEnabled = true
                    status.setTextColor(0xFFB3261E.toInt())
                    status.text = state.message
                }
                null -> Unit
            }
        }

        sendButton.setOnClickListener {
            val address = email.value()
            if (address.isBlank()) {
                status.setTextColor(0xFFB3261E.toInt())
                status.text = "Veuillez saisir votre adresse e-mail."
                return@setOnClickListener
            }
            if (!email.validateNow(emailError, emailRule())) {
                status.setTextColor(0xFFB3261E.toInt())
                status.text = "Veuillez saisir une adresse e-mail valide."
                return@setOnClickListener
            }
            authViewModel.forgotPassword(address)
        }

        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
    }
}
