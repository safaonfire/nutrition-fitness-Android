package tn.rnu.isetr.nutritionfitness

import android.content.Intent
import tn.rnu.isetr.nutritionfitness.ForgotPasswordActivity
import tn.rnu.isetr.nutritionfitness.HomeActivity
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.RegisterActivity

import android.os.Bundle
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import tn.rnu.isetr.nutritionfitness.data.NetworkResult
import tn.rnu.isetr.nutritionfitness.data.local.AppDatabase
import tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient
import tn.rnu.isetr.nutritionfitness.data.repository.AuthRepository
import tn.rnu.isetr.nutritionfitness.ui.ViewModelFactory
import tn.rnu.isetr.nutritionfitness.ui.auth.AuthViewModel

class MainActivity : AppCompatActivity() {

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

    private lateinit var email: EditText
    private lateinit var password: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ── Route based on persisted session ─────────────────────────────────
        // Observe once: if a session exists, skip the login screen entirely.
        authViewModel.authenticatedUser.observe(this) { user ->
            if (user != null) {
                startActivity(Intent(this, HomeActivity::class.java))
                finish()
            }
        }

        setContentView(R.layout.activity_login)

        email    = findViewById(R.id.emailInput)
        password = findViewById(R.id.passwordInput)
        status   = findViewById(R.id.statusText)

        // ── Password eye toggle ───────────────────────────────────────────────
        var passwordVisible = false
        findViewById<ImageButton>(R.id.togglePassword).setOnClickListener {
            passwordVisible = !passwordVisible
            password.transformationMethod = if (passwordVisible)
                HideReturnsTransformationMethod.getInstance()
            else
                PasswordTransformationMethod.getInstance()
            password.setSelection(password.text?.length ?: 0)
        }

        // ── Observe login result ──────────────────────────────────────────────
        authViewModel.loginState.observe(this) { result ->
            when (result) {
                is NetworkResult.Loading -> {
                    status.text = "Connexion en cours…"
                    status.setTextColor(getColor(R.color.text_muted))
                }
                is NetworkResult.Success -> {
                    // Session stored → authenticatedUser observer will redirect
                    status.text = ""
                }
                is NetworkResult.Error -> {
                    status.text = result.message
                    status.setTextColor(getColor(R.color.error_red))
                }
            }
        }

        // ── Buttons ───────────────────────────────────────────────────────────
        findViewById<Button>(R.id.loginButton).setOnClickListener {
            val emailVal = email.text.toString().trim()
            val pwVal    = password.text.toString()
            if (emailVal.isBlank() || pwVal.isBlank()) {
                status.text = "Veuillez saisir votre email et mot de passe."
                status.setTextColor(getColor(R.color.error_red))
                return@setOnClickListener
            }
            authViewModel.login(emailVal, pwVal)
        }

        // "Continuer avec Google" → Register (OAuth not implemented)
        findViewById<Button>(R.id.registerLink).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        // "Créer un compte" link
        findViewById<TextView>(R.id.signUpTextLink).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        // "Mot de passe oublié ?"
        findViewById<TextView>(R.id.forgotLink).setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }
    }
}
