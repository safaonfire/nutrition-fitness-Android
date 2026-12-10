package tn.rnu.isetr.nutritionfitness.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.HomeActivity
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.phoneRule
import tn.rnu.isetr.nutritionfitness.requiredRule
import tn.rnu.isetr.nutritionfitness.setupValidation
import tn.rnu.isetr.nutritionfitness.showStatusMessage
import tn.rnu.isetr.nutritionfitness.validateNow
import tn.rnu.isetr.nutritionfitness.value
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.ProfileViewModel

class ProfilPersonnelFragment : Fragment() {

    private val profileViewModel: ProfileViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
    private val authViewModel: AuthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    private var fieldsInitialized = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.view_profil_personnel, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val nom     = view.findViewById<EditText>(R.id.ppNomInput)
        val prenom  = view.findViewById<EditText>(R.id.ppPrenomInput)
        val email   = view.findViewById<EditText>(R.id.ppEmailInput)
        val phone   = view.findViewById<EditText>(R.id.ppPhoneInput)
        val nomErr  = view.findViewById<TextView>(R.id.ppNomError)
        val prenErr = view.findViewById<TextView>(R.id.ppPrenomError)
        val phErr   = view.findViewById<TextView>(R.id.ppPhoneError)
        val status  = view.findViewById<TextView>(R.id.ppStatusText)
        val confirm = view.findViewById<Button>(R.id.ppConfirmButton)

        // Email non modifiable
        email.isEnabled = false
        email.alpha = 0.6f

        nom.setupValidation(nomErr, requiredRule("Nom"))
        prenom.setupValidation(prenErr, requiredRule("Prénom"))
        phone.setupValidation(phErr, phoneRule(8))

        profileViewModel.profile.observe(viewLifecycleOwner) { user ->
            if (user != null && !fieldsInitialized) {
                fieldsInitialized = true
                nom.setText(user.nom)
                prenom.setText(user.prenom)
                email.setText(user.email)
                phone.setText(user.numTel)
            }
        }

        profileViewModel.updateState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is Resource.Loading -> {
                    confirm.isEnabled = false
                    status.showStatusMessage(loading = true)
                }
                is Resource.Success -> {
                    confirm.isEnabled = true
                    status.showStatusMessage(success = true, msg = "Profil personnel enregistré avec succès.")
                    profileViewModel.clearUpdateState()
                    viewLifecycleOwner.lifecycleScope.launch {
                        delay(1200)
                        (activity as? HomeActivity)?.navigateToWelcome()
                    }
                }
                is Resource.Error -> {
                    confirm.isEnabled = true
                    status.showStatusMessage(error = state.message)
                    if (state.isUnauthorized) authViewModel.invalidateLocalSession()
                }
                null -> Unit
            }
        }

        confirm.setOnClickListener {
            val valid = nom.validateNow(nomErr, requiredRule("Nom")) and
                prenom.validateNow(prenErr, requiredRule("Prénom")) and
                phone.validateNow(phErr, phoneRule(8))
            if (!valid) return@setOnClickListener

            profileViewModel.updatePersonalInfo(
                nom = nom.value(),
                prenom = prenom.value(),
                numTel = phone.value()
            )
        }
    }
}
