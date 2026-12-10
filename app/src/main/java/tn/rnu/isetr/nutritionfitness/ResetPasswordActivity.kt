package tn.rnu.isetr.nutritionfitness

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel

class ResetPasswordActivity : AppCompatActivity() {

    private lateinit var tokenInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var tokenError: TextView
    private lateinit var passwordError: TextView
    private lateinit var emailInfo: TextView
    private lateinit var status: TextView
    private lateinit var resetButton: Button

    private var openedViaDeepLink = false

    private val authViewModel: AuthViewModel by viewModels {
        (application as NutriFitApplication).viewModelFactory
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reset_password)

        tokenInput    = findViewById(R.id.tokenInput)
        passwordInput = findViewById(R.id.passwordInput)
        tokenError    = findViewById(R.id.tokenError)
        passwordError = findViewById(R.id.passwordError)
        emailInfo     = findViewById(R.id.emailInfo)
        status        = findViewById(R.id.statusText)
        resetButton   = findViewById(R.id.resetButton)

        // Supporte à la fois le deep link nutritionapp://reset-password?token=... et la saisie manuelle
        val deepLinkToken = intent?.data?.getQueryParameter("token").orEmpty()
        val emailExtra = intent.getStringExtra("email").orEmpty()
        if (deepLinkToken.isNotBlank()) {
            openedViaDeepLink = true
            tokenInput.setText(deepLinkToken)
            emailInfo.text = "Lien de réinitialisation détecté. Saisissez votre nouveau mot de passe."
        } else if (emailExtra.isNotBlank()) {
            emailInfo.text = "Entrez le code envoyé à $emailExtra"
        } else {
            emailInfo.text = "Entrez le code de réinitialisation reçu par e-mail."
        }

        tokenInput.setupValidation(tokenError, requiredRule("Le code de réinitialisation"))
        passwordInput.setupValidation(passwordError, passwordRule())

        observeResetState()

        resetButton.setOnClickListener {
            val valid = tokenInput.validateNow(tokenError, requiredRule("Le code de réinitialisation")) &&
                passwordInput.validateNow(passwordError, passwordRule())
            if (!valid) {
                status.setTextColor(0xFFB3261E.toInt())
                status.text = "Veuillez corriger les champs en rouge."
                return@setOnClickListener
            }
            authViewModel.resetPassword(
                token = tokenInput.value(),
                newPassword = passwordInput.text.toString(),
                checkTokenFirst = !openedViaDeepLink
            )
        }

        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
    }

    private fun observeResetState() {
        authViewModel.resetPasswordState.observe(this) { state ->
            when (state) {
                is Resource.Loading -> {
                    resetButton.isEnabled = false
                    status.setTextColor(0xFF59665D.toInt())
                    status.text = "Réinitialisation en cours…"
                }
                is Resource.Success -> {
                    resetButton.isEnabled = true
                    status.setTextColor(0xFF2E7D32.toInt())
                    status.text = state.data
                    authViewModel.clearResetPasswordState()
                    startActivity(
                        Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    finish()
                }
                is Resource.Error -> {
                    resetButton.isEnabled = true
                    status.setTextColor(0xFFB3261E.toInt())
                    status.text = state.message
                }
                null -> Unit
            }
        }
    }
}
