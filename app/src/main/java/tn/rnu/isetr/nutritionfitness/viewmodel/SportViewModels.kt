package tn.rnu.isetr.nutritionfitness.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.remote.ActiviteDto
import tn.rnu.isetr.nutritionfitness.data.remote.ActiviteRequest
import tn.rnu.isetr.nutritionfitness.data.remote.ComparaisonBundle
import tn.rnu.isetr.nutritionfitness.data.remote.ExerciceCatalogueDto
import tn.rnu.isetr.nutritionfitness.data.remote.HistoriqueBundle
import tn.rnu.isetr.nutritionfitness.data.remote.JournalActivites
import tn.rnu.isetr.nutritionfitness.data.remote.StatistiquesBundle
import tn.rnu.isetr.nutritionfitness.data.repository.SportRepository
import tn.rnu.isetr.nutritionfitness.data.repository.StatsRepository
import tn.rnu.isetr.nutritionfitness.model.Resource

// ── États UI partagés ────────────────────────────────────────────────────────

sealed class ExercicesUiState {
    object Loading : ExercicesUiState()
    data class Ready(val exercices: List<ExerciceCatalogueDto>) : ExercicesUiState()
    object Empty : ExercicesUiState()
    data class Error(val message: String, val isUnauthorized: Boolean = false) : ExercicesUiState()
}

sealed class JournalUiState {
    object Loading : JournalUiState()
    data class Ready(val journal: JournalActivites) : JournalUiState()
    object Empty : JournalUiState()
    data class Error(val message: String, val isUnauthorized: Boolean = false) : JournalUiState()
}

/** Résultat d'une écriture (POST/PUT/DELETE/Poids) avec calories renvoyées. */
sealed class SportActionState {
    object Idle : SportActionState()
    object Loading : SportActionState()
    data class Success(val message: String, val activite: ActiviteDto? = null) : SportActionState()
    data class Error(val message: String, val isUnauthorized: Boolean = false) : SportActionState()
}

sealed class StatsUiState {
    object Loading : StatsUiState()
    data class Ready(val stats: StatistiquesBundle, val jours: Int) : StatsUiState()
    data class Empty(val jours: Int) : StatsUiState()
    data class Error(val message: String, val isUnauthorized: Boolean = false) : StatsUiState()
}

sealed class HistoriqueUiState {
    object Loading : HistoriqueUiState()
    data class Ready(val historique: HistoriqueBundle) : HistoriqueUiState()
    object Empty : HistoriqueUiState()
    data class Error(val message: String, val isUnauthorized: Boolean = false) : HistoriqueUiState()
}

sealed class ComparaisonUiState {
    object Idle : ComparaisonUiState()
    object Loading : ComparaisonUiState()
    data class Ready(val bundle: ComparaisonBundle) : ComparaisonUiState()
    object Empty : ComparaisonUiState()
    data class Error(val message: String, val isUnauthorized: Boolean = false) : ComparaisonUiState()
}

// ── US19 : catalogue d'exercices ────────────────────────────────────────────

class ExercicesViewModel(private val repository: SportRepository) : ViewModel() {

    private val _state = MutableLiveData<ExercicesUiState>(ExercicesUiState.Loading)
    val state: LiveData<ExercicesUiState> = _state

    private var lastSearch: String? = null
    private var lastNiveau: String? = null

    init { refresh() }

    fun search(search: String?, niveau: String?) {
        lastSearch = search
        lastNiveau = niveau
        refresh()
    }

    fun refresh() {
        _state.value = ExercicesUiState.Loading
        viewModelScope.launch {
            _state.value = when (val r = repository.searchExercices(lastSearch, lastNiveau)) {
                is Resource.Success ->
                    if (r.data.isEmpty()) ExercicesUiState.Empty else ExercicesUiState.Ready(r.data)
                is Resource.Error -> ExercicesUiState.Error(r.message, r.isUnauthorized)
                else -> ExercicesUiState.Loading
            }
        }
    }
}

// ── US20 + US22 : journal d'activités ────────────────────────────────────────

class ActivitesViewModel(private val repository: SportRepository) : ViewModel() {

    private val _journalState = MutableLiveData<JournalUiState>(JournalUiState.Loading)
    val journalState: LiveData<JournalUiState> = _journalState

    private val _actionState = MutableLiveData<SportActionState>(SportActionState.Idle)
    val actionState: LiveData<SportActionState> = _actionState

    init { refresh(null, null) }

    fun refresh(debut: String? = null, fin: String? = null) {
        _journalState.value = JournalUiState.Loading
        viewModelScope.launch {
            _journalState.value = when (val r = repository.loadJournal(debut, fin)) {
                is Resource.Success -> {
                    if (r.data.activites.isEmpty()) JournalUiState.Empty
                    else JournalUiState.Ready(r.data)
                }
                is Resource.Error -> JournalUiState.Error(r.message, r.isUnauthorized)
                else -> JournalUiState.Loading
            }
        }
    }

    private fun validate(
        exerciceId: Int?, nom: String?, dateIso: String?, duree: Int?, intensite: String?
    ): String? = when {
        exerciceId == null && nom.isNullOrBlank() ->
            "Renseignez un nom d'activité ou choisissez un exercice."
        dateIso.isNullOrBlank() -> "La date est obligatoire."
        dateIso > SportRepository.todayIso() -> "La date ne peut pas être dans le futur."
        duree == null || duree <= 0 -> "La durée doit être supérieure à 0 minute."
        intensite.isNullOrBlank() || intensite !in SportRepository.INTENSITES ->
            "Intensité invalide (FAIBLE, MODEREE ou ELEVEE)."
        else -> null
    }

    fun addActivite(exerciceId: Int?, nom: String?, dateIso: String, duree: Int, intensite: String) {
        val error = validate(exerciceId, nom, dateIso, duree, intensite)
        if (error != null) {
            _actionState.value = SportActionState.Error(error)
            return
        }
        _actionState.value = SportActionState.Loading
        viewModelScope.launch {
            val request = ActiviteRequest(
                nom = nom?.trim()?.takeIf { exerciceId == null && !it.isNullOrBlank() },
                exerciceId = exerciceId,
                date = dateIso,
                dureeMinutes = duree,
                intensite = intensite
            )
            publishWrite(repository.addActivite(request), "Activité enregistrée.")
        }
    }

    fun updateActivite(id: Int, nom: String?, dateIso: String?, duree: Int?, intensite: String?) {
        val error = validate(null, nom ?: "exercice", dateIso, duree, intensite)
        if (error != null) {
            _actionState.value = SportActionState.Error(error)
            return
        }
        _actionState.value = SportActionState.Loading
        viewModelScope.launch {
            val request = ActiviteRequest(
                nom = nom?.trim()?.takeIf { it.isNotBlank() },
                date = dateIso,
                dureeMinutes = duree,
                intensite = intensite
            )
            publishWrite(repository.updateActivite(id, request), "Activité modifiée.")
        }
    }

    fun deleteActivite(id: Int) {
        _actionState.value = SportActionState.Loading
        viewModelScope.launch {
            val r = repository.deleteActivite(id)
            _actionState.value = when (r) {
                is Resource.Success -> {
                    refresh()
                    SportActionState.Success("Activité supprimée.")
                }
                is Resource.Error -> SportActionState.Error(r.message, r.isUnauthorized)
                else -> SportActionState.Idle
            }
        }
    }

    private suspend fun publishWrite(r: Resource<ActiviteDto>, successMsg: String) {
        _actionState.value = when (r) {
            is Resource.Success -> {
                refresh()
                val kcal = r.data.calories?.let { " ${it.toInt()} kcal calculées par le serveur." } ?: ""
                SportActionState.Success(successMsg + kcal, r.data)
            }
            is Resource.Error -> SportActionState.Error(r.message, r.isUnauthorized)
            else -> SportActionState.Idle
        }
    }

    fun clearActionState() { _actionState.value = SportActionState.Idle }
}

// ── US37 : statistiques ─────────────────────────────────────────────────────

class StatistiquesViewModel(private val repository: StatsRepository) : ViewModel() {

    private val _state = MutableLiveData<StatsUiState>(StatsUiState.Loading)
    val state: LiveData<StatsUiState> = _state

    private val _poidsActionState = MutableLiveData<SportActionState>(SportActionState.Idle)
    val poidsActionState: LiveData<SportActionState> = _poidsActionState

    fun load(jours: Int = 7) {
        _state.value = StatsUiState.Loading
        viewModelScope.launch {
            _state.value = when (val r = repository.fetchStatistiques(jours)) {
                is Resource.Success -> {
                    val s = r.data
                    if (s.courbePoids.isEmpty() && s.barresCalories.isEmpty()
                        && (s.totalCalories ?: 0) == 0 && (s.totalMinutes ?: 0) == 0) {
                        StatsUiState.Empty(jours)
                    } else {
                        StatsUiState.Ready(s, jours)
                    }
                }
                is Resource.Error -> StatsUiState.Error(r.message, r.isUnauthorized)
                else -> StatsUiState.Loading
            }
        }
    }

    fun addPoids(poids: Double, dateIso: String, note: String?) {
        _poidsActionState.value = SportActionState.Loading
        viewModelScope.launch {
            _poidsActionState.value = when (val r = repository.addPoids(poids, dateIso, note)) {
                is Resource.Success -> {
                    load()
                    SportActionState.Success("Pesée enregistrée.")
                }
                is Resource.Error -> SportActionState.Error(r.message, r.isUnauthorized)
                else -> SportActionState.Idle
            }
        }
    }

    fun clearPoidsActionState() { _poidsActionState.value = SportActionState.Idle }
}

// ── US38 : historique + comparaison ─────────────────────────────────────────

class ProgressViewModel(private val repository: StatsRepository) : ViewModel() {

    private val _historiqueState = MutableLiveData<HistoriqueUiState>(HistoriqueUiState.Loading)
    val historiqueState: LiveData<HistoriqueUiState> = _historiqueState

    private val _comparaisonState = MutableLiveData<ComparaisonUiState>(ComparaisonUiState.Idle)
    val comparaisonState: LiveData<ComparaisonUiState> = _comparaisonState

    init { refreshHistorique(null, null) }

    fun refreshHistorique(debut: String?, fin: String?) {
        _historiqueState.value = HistoriqueUiState.Loading
        viewModelScope.launch {
            _historiqueState.value = when (val r = repository.fetchHistorique(debut, fin)) {
                is Resource.Success -> {
                    val h = r.data
                    if (h.poids.isEmpty() && h.changementsObjectif.isEmpty() && h.activites.isEmpty()) {
                        HistoriqueUiState.Empty
                    } else {
                        HistoriqueUiState.Ready(h)
                    }
                }
                is Resource.Error -> HistoriqueUiState.Error(r.message, r.isUnauthorized)
                else -> HistoriqueUiState.Loading
            }
        }
    }

    fun comparer(p1debut: String, p1fin: String, p2debut: String, p2fin: String) {
        _comparaisonState.value = ComparaisonUiState.Loading
        viewModelScope.launch {
            _comparaisonState.value = when (val r = repository.fetchComparaison(p1debut, p1fin, p2debut, p2fin)) {
                is Resource.Success -> {
                    val b = r.data
                    if (b.periode1 == null && b.periode2 == null) ComparaisonUiState.Empty
                    else ComparaisonUiState.Ready(b)
                }
                is Resource.Error -> ComparaisonUiState.Error(r.message, r.isUnauthorized)
                else -> ComparaisonUiState.Idle
            }
        }
    }
}
