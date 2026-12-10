package tn.rnu.isetr.nutritionfitness

import android.content.Intent
import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel

class ResetPasswordActivity : AppCompatActivity() {

    private lateinit var passwordInput: EditText
    private lateinit var confirmInput: EditText
    private lateinit var status: TextView
    private lateinit var resetButton: Button
    private var token: String = ""

    private val authViewModel: AuthViewModel by viewModels {
        (application as NutriFitApplication).viewModelFactory
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reset_password)

        passwordInput = findViewById(R.id.newPasswordInput)
        confirmInput  = findViewById(R.id.confirmPasswordInput)
        status        = findViewById(R.id.statusText)
        resetButton   = findViewById(R.id.resetButton)

        bindPasswordToggle(passwordInput, findViewById(R.id.toggleNewPassword))
        bindPasswordToggle(confirmInput, findViewById(R.id.toggleConfirmPassword))

        applyDeepLinkToken(intent)
        observeResetState()

        resetButton.setOnClickListener {
            validateAndReset(passwordInput.text.toString(), confirmInput.text.toString())
        }

        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyDeepLinkToken(intent)
    }

    private fun applyDeepLinkToken(intent: Intent?) {
        // Read token from deep link: nutritionapp://reset-password?token=...
        token = intent?.data?.getQueryParameter("token").orEmpty()
        if (token.isBlank()) {
            showError("Lien invalide. Redemandez un e-mail de réinitialisation.")
            resetButton.isEnabled = false
        } else {
            status.text = ""
            resetButton.isEnabled = true
        }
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
                    showError(state.message)
                }
                null -> Unit
            }
        }
    }

    private fun validateAndReset(password: String, confirm: String) {
        when {
            password.isBlank() -> showError("Veuillez saisir un nouveau mot de passe.")
            password != confirm -> showError("Les mots de passe ne correspondent pas.")
            password.length < 8 || password.length > 12 ->
                showError("Le mot de passe doit contenir entre 8 et 12 caractères.")
            !password.any { it.isUpperCase() } ->
                showError("Le mot de passe doit contenir au moins une majuscule.")
            !password.any { it.isLowerCase() } ->
                showError("Le mot de passe doit contenir au moins une minuscule.")
            !password.any { it.isDigit() } ->
                showError("Le mot de passe doit contenir au moins un chiffre.")
            !password.any { !it.isLetterOrDigit() } ->
                showError("Le mot de passe doit contenir au moins un symbole.")
            else -> authViewModel.resetPassword(token = token, newPassword = password, checkTokenFirst = false)
        }
    }

    private fun bindPasswordToggle(input: EditText, toggle: ImageButton) {
        var visible = false
        toggle.setOnClickListener {
            visible = !visible
            input.transformationMethod = if (visible) {
                HideReturnsTransformationMethod.getInstance()
            } else {
                PasswordTransformationMethod.getInstance()
            }
            input.setSelection(input.text?.length ?: 0)
        }
    }

    private fun showError(msg: String) {
        status.setTextColor(0xFFB3261E.toInt())
        status.text = msg
    }
}
