package tn.rnu.isetr.nutritionfitness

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

class ForgotPasswordActivity : AppCompatActivity() {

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
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_forgot_password)

        email  = findViewById(R.id.emailInput)
        status = findViewById(R.id.statusText)

        authViewModel.forgotState.observe(this) { result ->
            when (result) {
                is NetworkResult.Loading -> {
                    status.text = "Envoi en cours…"
                    status.setTextColor(getColor(R.color.text_muted))
                }
                is NetworkResult.Success -> {
                    val address = email.text.toString().trim()
                    status.text = "Un lien de réinitialisation a été envoyé à $address."
                    status.setTextColor(getColor(R.color.green_dark))
                    email.text.clear()
                }
                is NetworkResult.Error -> {
                    val msg = result.message
                    status.text = if (msg.contains("404") || msg.contains("n'existe pas", true)
                        || msg.contains("not found", true)) {
                        "Cet e-mail n'existe pas."
                    } else {
                        "Échec de l'envoi : $msg"
                    }
                    status.setTextColor(getColor(R.color.error_red))
                }
            }
        }

        findViewById<Button>(R.id.sendButton).setOnClickListener {
            val address = email.text.toString().trim()
            if (address.isBlank()) {
                status.text = "Veuillez saisir votre adresse e-mail."
                status.setTextColor(getColor(R.color.error_red))
                return@setOnClickListener
            }
            authViewModel.forgotPassword(address)
        }

        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
    }
}
