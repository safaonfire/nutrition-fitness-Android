package tn.rnu.isetr.nutritionfitness.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.HomeActivity
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.dateRule
import tn.rnu.isetr.nutritionfitness.dateToIso
import tn.rnu.isetr.nutritionfitness.doubleRule
import tn.rnu.isetr.nutritionfitness.isoToDisplay
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.setupValidation
import tn.rnu.isetr.nutritionfitness.showStatusMessage
import tn.rnu.isetr.nutritionfitness.validateNow
import tn.rnu.isetr.nutritionfitness.value
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.ProfileViewModel

class ProfilPhysiqueFragment : Fragment() {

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
    ): View = inflater.inflate(R.layout.view_profil_physique, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val dateNaissance = view.findViewById<EditText>(R.id.phAgeInput)
        val poids         = view.findViewById<EditText>(R.id.phPoidsInput)
        val taille        = view.findViewById<EditText>(R.id.phTailleInput)
        val sexe          = view.findViewById<Spinner>(R.id.phSexeSpinner)
        val dateErr       = view.findViewById<TextView>(R.id.phAgeError)
        val poiErr        = view.findViewById<TextView>(R.id.phPoidsError)
        val talErr        = view.findViewById<TextView>(R.id.phTailleError)
        val status        = view.findViewById<TextView>(R.id.phStatusText)
        val confirm       = view.findViewById<Button>(R.id.phConfirmButton)

        sexe.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, listOf("HOMME", "FEMME"))

        dateNaissance.setupValidation(dateErr, dateRule())
        poids.setupValidation(poiErr, doubleRule("Le poids", 20.0, 350.0))
        taille.setupValidation(talErr, doubleRule("La taille", 0.80, 2.50))

        profileViewModel.profile.observe(viewLifecycleOwner) { user ->
            if (user != null && !fieldsInitialized) {
                fieldsInitialized = true
                dateNaissance.setText(isoToDisplay(user.dateNaissance))
                if (user.poids > 0.0) poids.setText(user.poids.toString())
                if (user.taille > 0.0) taille.setText(user.taille.toString())
                sexe.setSelection(if (user.sexe == "FEMME") 1 else 0)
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
                    status.showStatusMessage(success = true, msg = "Profil physique enregistré avec succès.")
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
            val valid = dateNaissance.validateNow(dateErr, dateRule()) and
                poids.validateNow(poiErr, doubleRule("Le poids", 20.0, 350.0)) and
                taille.validateNow(talErr, doubleRule("La taille", 0.80, 2.50))
            if (!valid) return@setOnClickListener

            profileViewModel.updatePhysicalInfo(
                dateNaissanceIso = dateToIso(dateNaissance.value()),
                poids = poids.value().toDouble(),
                taille = taille.value().toDouble(),
                sexe = sexe.selectedItem.toString()
            )
        }
    }
}
