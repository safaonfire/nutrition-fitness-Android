package tn.rnu.isetr.nutritionfitness

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.local.UserEntity
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel

class MainActivity : AppCompatActivity() {

    private lateinit var email: EditText
    private lateinit var password: EditText
    private lateinit var status: TextView
    private lateinit var emailError: TextView
    private lateinit var passwordError: TextView
    private lateinit var loginButton: Button
    private lateinit var googleLoginButton: Button

    private var hasNavigatedHome = false

    private val authViewModel: AuthViewModel by viewModels {
        (application as NutriFitApplication).viewModelFactory
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        email             = findViewById(R.id.emailInput)
        password          = findViewById(R.id.passwordInput)
        status            = findViewById(R.id.statusText)
        emailError        = findViewById(R.id.emailError)
        passwordError     = findViewById(R.id.passwordError)
        loginButton       = findViewById(R.id.loginButton)
        googleLoginButton = findViewById(R.id.googleLoginButton)

        email.setupValidation(emailError, emailRule())
        password.setupValidation(passwordError, requiredRule("Mot de passe"))

        observeAuth()

        // ── Connexion classique ───────────────────────────────────────────
        loginButton.setOnClickListener {
            val valid = email.validateNow(emailError, emailRule()) &&
                        password.validateNow(passwordError, requiredRule("Mot de passe"))
            if (!valid) {
                status.text = "Veuillez corriger les champs en rouge."
                return@setOnClickListener
            }
            status.text = ""
            authViewModel.login(email.value(), password.text.toString())
        }

        // ── Connexion Google ──────────────────────────────────────────────
        googleLoginButton.setOnClickListener {
            lifecycleScope.launch { lancerSelecteurGoogle() }
        }

        // ── Navigation ───────────────────────────────────────────────────
        findViewById<Button>(R.id.registerLink).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
        findViewById<Button>(R.id.forgotLink).setOnClickListener {
            startActivity(Intent(this, ForgotPasswordActivity::class.java))
        }
    }

    private fun observeAuth() {
        // Gestion de session persistante via Room : maintient l'utilisateur connecté
        authViewModel.authenticatedUser.observe(this) { user ->
            if (user != null && user.isAuthenticated) {
                navigateHome(user)
            }
        }

        authViewModel.loginState.observe(this) { state ->
            when (state) {
                is Resource.Loading -> {
                    loginButton.isEnabled = false
                    googleLoginButton.isEnabled = false
                    status.setTextColor(0xFF59665D.toInt())
                    status.text = "Connexion en cours…"
                }
                is Resource.Success -> {
                    loginButton.isEnabled = true
                    googleLoginButton.isEnabled = true
                    status.text = ""
                    authViewModel.clearLoginState()
                    navigateHome(state.data)
                }
                is Resource.Error -> {
                    loginButton.isEnabled = true
                    googleLoginButton.isEnabled = true
                    status.setTextColor(0xFFB3261E.toInt())
                    status.text = state.message
                }
                null -> Unit
            }
        }
    }

    private fun navigateHome(user: UserEntity) {
        if (hasNavigatedHome) return
        hasNavigatedHome = true
        val intent = Intent(this, HomeActivity::class.java).apply {
            putExtra("email", user.email)
            putExtra("nom", user.nom)
            putExtra("prenom", user.prenom)
            putExtra("objectif", user.objectif)
        }
        startActivity(intent)
        finish()
    }

    private suspend fun lancerSelecteurGoogle() {
        status.setTextColor(0xFF59665D.toInt())
        status.text = "Connexion Google en cours…"
        try {
            val googleOption = GetGoogleIdOption.Builder()
                .setServerClientId(getString(R.string.google_web_client_id))
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()

            val result = CredentialManager.create(this).getCredential(
                context = this,
                request = request
            )

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                authViewModel.loginWithGoogle(googleCredential.idToken)
            } else {
                status.setTextColor(0xFFB3261E.toInt())
                status.text = "Type d'identifiant Google non reconnu."
            }
        } catch (_: GetCredentialException) {
            status.setTextColor(0xFFB3261E.toInt())
            status.text = "Connexion Google annulée ou impossible."
        } catch (e: Exception) {
            status.setTextColor(0xFFB3261E.toInt())
            status.text = "Erreur : ${e.message ?: "serveur inaccessible"}."
        }
    }
}
