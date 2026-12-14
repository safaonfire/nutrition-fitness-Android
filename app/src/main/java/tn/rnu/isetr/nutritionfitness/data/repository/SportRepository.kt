package tn.rnu.isetr.nutritionfitness.data.repository

import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import tn.rnu.isetr.nutritionfitness.data.remote.ActiviteDto
import tn.rnu.isetr.nutritionfitness.data.remote.ActiviteRequest
import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.ExerciceCatalogueDto
import tn.rnu.isetr.nutritionfitness.data.remote.JournalActivites
import tn.rnu.isetr.nutritionfitness.model.Resource
import java.time.LocalDate

/**
 * Repository du suivi sportif personnel :
 *  - US19 : catalogue d'exercices (recherche nom + filtre niveau)
 *  - US20 : CRUD du journal d'activités (calories fournies par le backend)
 *  - US22 : historique des activités avec totaux (totalMinutes / totalCalories)
 *
 * Aucune calorie n'est calculée côté mobile.
 */
class SportRepository(private val api: ApiService) {

    // ── US19 : catalogue ─────────────────────────────────────────────────────

    suspend fun searchExercices(search: String?, niveau: String?): Resource<List<ExerciceCatalogueDto>> {
        return try {
            val response = api.getExercices(
                search = search?.trim()?.takeIf { it.isNotBlank() },
                niveau = niveau?.takeIf { it.isNotBlank() && it != NIVEAU_TOUS }
            )
            if (response.isSuccessful) {
                Resource.Success(
                    response.extractList("exercices", "contenu", "liste") {
                        TypeToken<List<ExerciceCatalogueDto>>()
                    }
                )
            } else {
                JsonTreeParsers.httpError(response, "Impossible de charger le catalogue d'exercices.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    // ── US20 : CRUD activités ────────────────────────────────────────────────

    suspend fun addActivite(request: ActiviteRequest): Resource<ActiviteDto> {
        return try {
            val response = api.addActivite(request)
            if (response.isSuccessful) {
                val created = JsonTreeParsers.parseBody(response.body(), ActiviteDto::class.java)
                if (created != null && created.id != null) Resource.Success(created)
                else Resource.Error("Activité créée mais réponse illisible.")
            } else {
                JsonTreeParsers.httpError(response, "Échec de l'enregistrement de l'activité.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun updateActivite(id: Int, request: ActiviteRequest): Resource<ActiviteDto> {
        return try {
            val response = api.updateActivite(id, request)
            if (response.isSuccessful) {
                val updated = JsonTreeParsers.parseBody(response.body(), ActiviteDto::class.java)
                if (updated != null) Resource.Success(updated)
                else Resource.Success(ActiviteDto(id = id))
            } else {
                JsonTreeParsers.httpError(response, "Échec de la modification de l'activité.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun deleteActivite(id: Int): Resource<Unit> {
        return try {
            val response = api.deleteActivite(id)
            if (response.isSuccessful || response.code() == 204) Resource.Success(Unit)
            else JsonTreeParsers.httpError(response, "Échec de la suppression de l'activité.")
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    // ── US22 : journal + totaux ───────────────────────────────────────────────

    /**
     * Journal chronologique (du plus récent au plus ancien) avec totaux.
     * @param debut "AAAA-MM-JJ" ou null ; @param fin idem.
     */
    suspend fun loadJournal(debut: String?, fin: String?): Resource<JournalActivites> {
        return try {
            val response = api.getActivites(
                debut = debut?.takeIf { it.isNotBlank() },
                fin = fin?.takeIf { it.isNotBlank() }
            )
            if (response.isSuccessful) {
                val root = response.body()
                if (root == null) {
                    Resource.Success(JournalActivites())
                } else if (root.isJsonArray) {
                    val activites = JsonTreeParsers.parseListElement(
                        root, TypeToken<List<ActiviteDto>>()
                    )
                    Resource.Success(
                        JournalActivites(
                            activites = activites,
                            totalMinutes = activites.sumOf { it.dureeMinutes ?: 0 },
                            totalCalories = activites.sumOf { (it.calories ?: 0.0).toInt() }
                        )
                    )
                } else {
                    val obj = root.asJsonObject
                    val activites = JsonTreeParsers.parseListElement(
                        obj.get("activites") ?: obj.get("liste") ?: obj.get("contenu"),
                        TypeToken<List<ActiviteDto>>()
                    )
                    Resource.Success(
                        JournalActivites(
                            activites = activites,
                            totalMinutes = obj.pickInt("totalMinutes", "minutesTotales")
                                ?: activites.sumOf { it.dureeMinutes ?: 0 },
                            totalCalories = obj.pickInt("totalCalories", "caloriesTotales")
                                ?: activites.sumOf { (it.calories ?: 0.0).toInt() }
                        )
                    )
                }
            } else {
                JsonTreeParsers.httpError(response, "Impossible de charger votre journal d'activités.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    companion object {
        const val NIVEAU_TOUS = "TOUS"
        val NIVEAUX = listOf(NIVEAU_TOUS, "debutant", "intermediaire", "avance")
        val INTENSITES = listOf("FAIBLE", "MODEREE", "ELEVEE")

        fun todayIso(): String = LocalDate.now().toString()
    }
}
