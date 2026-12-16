package tn.rnu.isetr.nutritionfitness.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.local.ScanRepasEntity
import tn.rnu.isetr.nutritionfitness.data.repository.ScanRepasRepository

/**
 * Historique local des scans IA de repas (Room, scopé au client connecté).
 */
class ScanHistoryViewModel(
    private val scanRepasRepository: ScanRepasRepository
) : ViewModel() {

    val scans: LiveData<List<ScanRepasEntity>> = scanRepasRepository.scansFlow.asLiveData()

    fun detail(scan: ScanRepasEntity) = scanRepasRepository.parserDetail(scan)

    fun fichierImage(scan: ScanRepasEntity) = scanRepasRepository.fichierImage(scan)

    fun supprimer(scan: ScanRepasEntity) {
        viewModelScope.launch {
            scanRepasRepository.supprimerScan(scan)
        }
    }
}
