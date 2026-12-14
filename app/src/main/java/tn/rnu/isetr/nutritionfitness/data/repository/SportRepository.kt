package tn.rnu.isetr.nutritionfitness.data.repository

import com.google.gson.JsonElement
import com.google.gson.JsonObject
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
                    JsonTreeParsers.listFromBody(
                        response.body(),
                        JsonTreeParsers.listTypeOf(ExerciceCatalogueDto::class.java),
                        "exercices", "contenu", "liste"
                    )
                )
            } else {
                NetworkErrorParser.toHttpError(response, "Impossible de charger le catalogue d'exercices.")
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
                val created = JsonTreeParsers.parseOne(response.body(), ActiviteDto::class.java)
                if (created != null && created.id != null) Resource.Success(created)
                else Resource.Error("Activité créée mais réponse illisible.")
            } else {
                NetworkErrorParser.toHttpError(response, "Échec de l'enregistrement de l'activité.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun updateActivite(id: Int, request: ActiviteRequest): Resource<ActiviteDto> {
        return try {
            val response = api.updateActivite(id, request)
            if (response.isSuccessful) {
                val updated = JsonTreeParsers.parseOne(response.body(), ActiviteDto::class.java)
                if (updated != null) Resource.Success(updated)
                else Resource.Success(ActiviteDto(id = id))
            } else {
                NetworkErrorParser.toHttpError(response, "Échec de la modification de l'activité.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun deleteActivite(id: Int): Resource<Unit> {
        return try {
            val response = api.deleteActivite(id)
            if (response.isSuccessful || response.code() == 204) Resource.Success(Unit)
            else NetworkErrorParser.toHttpError(response, "Échec de la suppression de l'activité.")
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
                Resource.Success(parseJournal(response.body()))
            } else {
                NetworkErrorParser.toHttpError(response, "Impossible de charger votre journal d'activités.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    private fun parseJournal(root: JsonElement?): JournalActivites {
        val type = JsonTreeParsers.listTypeOf(ActiviteDto::class.java)
        if (root == null || root.isJsonNull) return JournalActivites()

        val activites: List<ActiviteDto> = if (root.isJsonArray) {
            JsonTreeParsers.parseList(root, type)
        } else if (root.isJsonObject) {
            JsonTreeParsers.listFromBody(
                root, type, "activites", "liste", "contenu"
            )
        } else {
            emptyList()
        }

        var totalMinutes = activites.sumOf { it.dureeMinutes ?: 0 }
        var totalCalories = activites.sumOf { (it.calories ?: 0.0).toInt() }

        if (root.isJsonObject) {
            val obj: JsonObject = root.asJsonObject
            JsonTreeParsers.pickInt(obj, "totalMinutes", "minutesTotales")?.let { totalMinutes = it }
            JsonTreeParsers.pickInt(obj, "totalCalories", "caloriesTotales")?.let { totalCalories = it }
        }

        return JournalActivites(
            activites = activites,
            totalMinutes = totalMinutes,
            totalCalories = totalCalories
        )
    }

    companion object {
        const val NIVEAU_TOUS = "TOUS"
        val NIVEAUX = listOf(NIVEAU_TOUS, "debutant", "intermediaire", "avance")
        val INTENSITES = listOf("FAIBLE", "MODEREE", "ELEVEE")

        fun todayIso(): String = LocalDate.now().toString()
    }
}
