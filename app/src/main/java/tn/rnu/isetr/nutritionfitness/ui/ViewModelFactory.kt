package tn.rnu.isetr.nutritionfitness.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

/**
 * Generic factory that accepts a lambda to construct any ViewModel.
 * Usage:  ViewModelProvider(this, ViewModelFactory { MyViewModel(repo) })
 */
class ViewModelFactory<VM : ViewModel>(
    private val creator: () -> VM
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = creator() as T
}
