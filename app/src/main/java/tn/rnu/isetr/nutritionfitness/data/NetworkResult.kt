package tn.rnu.isetr.nutritionfitness.data

/**
 * Sealed wrapper returned by every Repository function.
 * ViewModels never deal with raw Retrofit Responses or exceptions.
 */
sealed class NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>()
    data class Error(val message: String) : NetworkResult<Nothing>()
    object Loading : NetworkResult<Nothing>()
}
