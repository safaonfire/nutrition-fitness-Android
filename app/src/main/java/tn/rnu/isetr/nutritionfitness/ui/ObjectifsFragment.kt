package tn.rnu.isetr.nutritionfitness.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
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
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.showStatusMessage
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.ProfileViewModel

class ObjectifsFragment : Fragment() {

    private val goalCodes  = listOf("perdre_poids", "gagne_poids", "maintenir_masse", "ameliorer_condition")
    private val goalLabels = listOf("Perdre du poids", "Prendre de la masse", "Maintenir le poids", "Améliorer ma condition")

    private val profileViewModel: ProfileViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
    private val authViewModel: AuthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    private var spinnerInitialized = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.view_objectifs, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val goalSpinner = view.findViewById<Spinner>(R.id.objGoalSpinner)
        val status      = view.findViewById<TextView>(R.id.objStatusText)
        val confirm     = view.findViewById<Button>(R.id.objConfirmButton)

        goalSpinner.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, goalLabels)

        profileViewModel.profile.observe(viewLifecycleOwner) { user ->
            if (user != null && !spinnerInitialized) {
                spinnerInitialized = true
                goalSpinner.setSelection(goalCodes.indexOf(user.objectif).coerceAtLeast(0))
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
                    status.showStatusMessage(success = true, msg = "Objectif enregistré avec succès.")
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
            val selectedCode = goalCodes[goalSpinner.selectedItemPosition]
            profileViewModel.updateObjective(selectedCode)
        }
    }
}
