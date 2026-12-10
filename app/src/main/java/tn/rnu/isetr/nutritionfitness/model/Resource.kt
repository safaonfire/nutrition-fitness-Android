package tn.rnu.isetr.nutritionfitness.model

/**
 * Représente l'état d'une opération asynchrone exposée par les Repositories et ViewModels.
 */
sealed class Resource<out T> {
    data object Loading : Resource<Nothing>()
    data class Success<T>(val data: T, val message: String? = null) : Resource<T>()
    data class Error(val message: String, val isUnauthorized: Boolean = false) : Resource<Nothing>()
}
