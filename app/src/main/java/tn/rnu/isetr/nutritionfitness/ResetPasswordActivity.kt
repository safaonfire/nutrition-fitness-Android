package tn.rnu.isetr.nutritionfitness

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import tn.rnu.isetr.nutritionfitness.data.NetworkResult
import tn.rnu.isetr.nutritionfitness.data.local.AppDatabase
import tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient
import tn.rnu.isetr.nutritionfitness.data.repository.AuthRepository
import tn.rnu.isetr.nutritionfitness.ui.ViewModelFactory
import tn.rnu.isetr.nutritionfitness.ui.auth.AuthViewModel

class ResetPasswordActivity : AppCompatActivity() {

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

    private lateinit var passwordInput: EditText
    private lateinit var confirmInput: EditText
    private lateinit var status: TextView
    private var token: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reset_password)

        passwordInput = findViewById(R.id.newPasswordInput)
        confirmInput  = findViewById(R.id.confirmPasswordInput)
        status        = findViewById(R.id.statusText)

        // Read token from deep link: nutritionapp://reset-password?token=...
        token = intent?.data?.getQueryParameter("token") ?: ""

        if (token.isBlank()) {
            status.text = "Lien invalide. Redemandez un e-mail de réinitialisation."
            status.setTextColor(getColor(R.color.error_red))
            findViewById<Button>(R.id.resetButton).isEnabled = false
        }

        authViewModel.resetState.observe(this) { result ->
            when (result) {
                is NetworkResult.Loading -> {
                    status.text = "Réinitialisation en cours…"
                    status.setTextColor(getColor(R.color.text_muted))
                }
                is NetworkResult.Success -> {
                    status.text = "Mot de passe réinitialisé avec succès !"
                    status.setTextColor(getColor(R.color.green_dark))
                    startActivity(
                        Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    finish()
                }
                is NetworkResult.Error -> {
                    val msg = result.message
                    status.text = when {
                        msg.contains("404") || msg.contains("invalide", true) ->
                            "Ce lien est invalide ou a déjà été utilisé."
                        msg.contains("410") || msg.contains("expiré", true) ->
                            "Ce lien a expiré (15 min). Redemandez un e-mail."
                        else -> "Échec : $msg"
                    }
                    status.setTextColor(getColor(R.color.error_red))
                }
            }
        }

        findViewById<Button>(R.id.resetButton).setOnClickListener {
            val password = passwordInput.text.toString()
            val confirm  = confirmInput.text.toString()
            validateAndReset(password, confirm)
        }

        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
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
            else -> authViewModel.resetPassword(token, password)
        }
    }

    private fun showError(msg: String) {
        status.text = msg
        status.setTextColor(getColor(R.color.error_red))
    }
}
