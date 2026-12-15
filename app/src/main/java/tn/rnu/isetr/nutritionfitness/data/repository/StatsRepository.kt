package tn.rnu.isetr.nutritionfitness.data.repository

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import tn.rnu.isetr.nutritionfitness.data.remote.ActiviteDto
import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.CaloriesPointDto
import tn.rnu.isetr.nutritionfitness.data.remote.ChangementObjectifDto
import tn.rnu.isetr.nutritionfitness.data.remote.ComparaisonBundle
import tn.rnu.isetr.nutritionfitness.data.remote.ComparaisonResume
import tn.rnu.isetr.nutritionfitness.data.remote.HistoriqueBundle
import tn.rnu.isetr.nutritionfitness.data.remote.HistoriquePoidsEntree
import tn.rnu.isetr.nutritionfitness.data.remote.PoidsPointDto
import tn.rnu.isetr.nutritionfitness.data.remote.PoidsRequest
import tn.rnu.isetr.nutritionfitness.data.remote.StatistiquesBundle
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * Repository des statistiques et progrès :
 *  - US37 : saisie de poids (201), courbe poids (kg), barres calories (kcal),
 *    écran consolidé GET /api/clients/statistiques?jours=
 *  - US38 : historique consolidé + comparaison de deux périodes
 *
 * Aucune calorie n'est calculée côté mobile.
 */
class StatsRepository(private val api: ApiService) {

    // ── US37 : saisie de poids (201) ────────────────────────────────────────

    suspend fun addPoids(poids: Double, dateIso: String?, note: String?): Resource<Unit> {
        return try {
            val response = api.addPoids(PoidsRequest(poids = poids, date = dateIso, note = note))
            if (response.isSuccessful) Resource.Success(Unit)
            else NetworkErrorParser.toHttpError(response, "Échec de l'enregistrement du poids.")
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    // ── US37 : écran statistiques consolidé ─────────────────────────────────

    suspend fun fetchStatistiques(jours: Int): Resource<StatistiquesBundle> {
        return try {
            val response = api.getStatistiques(jours)
            if (response.isSuccessful) {
                Resource.Success(parseStatistiques(response.body()))
            } else {
                NetworkErrorParser.toHttpError(response, "Impossible de charger vos statistiques.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    private fun parseStatistiques(root: JsonElement?): StatistiquesBundle {
        if (root == null || !root.isJsonObject) return StatistiquesBundle()
        val obj: JsonObject = root.asJsonObject

        return StatistiquesBundle(
            objectif = JsonTreeParsers.pickString(obj,
                "objectif"),
            poidsActuel = JsonTreeParsers.pickDouble(obj,
                "poidsActuel", "poidsCourant", "poidsActuelKg"),
            courbePoids = JsonTreeParsers.parseList(
                JsonTreeParsers.pick(obj,
                    "courbePoids", "courbe", "pointsPoids", "poids", "pesees"),
                JsonTreeParsers.listTypeOf(PoidsPointDto::class.java)
            ),
            barresCalories = JsonTreeParsers.parseList(
                JsonTreeParsers.pick(obj,
                    // backend real names first
                    "caloriesDepenseesParJour", "caloriesParJour",
                    // fallbacks
                    "barresCalories", "barres", "pointsCalories", "calories"),
                JsonTreeParsers.listTypeOf(CaloriesPointDto::class.java)
            ),
            totalMinutes = JsonTreeParsers.pickInt(obj,
                // backend real names first
                "minutesSportives", "minutesTotales",
                // fallbacks
                "totalMinutes"),
            totalCalories = JsonTreeParsers.pickInt(obj,
                // backend real names first
                "caloriesDepenseesTotal", "caloriesTotales",
                // fallbacks
                "totalCalories")
        )
    }

    // ── US38 : historique consolidé ─────────────────────────────────────────

    suspend fun fetchHistorique(debut: String?, fin: String?): Resource<HistoriqueBundle> {
        return try {
            val response = api.getHistorique(
                debut = debut?.takeIf { it.isNotBlank() },
                fin = fin?.takeIf { it.isNotBlank() }
            )
            if (response.isSuccessful) {
                Resource.Success(parseHistorique(response.body()))
            } else {
                NetworkErrorParser.toHttpError(response, "Impossible de charger votre historique.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    private fun parseHistorique(root: JsonElement?): HistoriqueBundle {
        if (root == null || !root.isJsonObject) return HistoriqueBundle()
        val obj: JsonObject = root.asJsonObject

        // Log raw JSON to help debug field name mismatches
        android.util.Log.d("HISTORIQUE_RAW", obj.toString())

        return HistoriqueBundle(
            poids = JsonTreeParsers.parseList(
                JsonTreeParsers.pick(obj, "poids", "pesees", "historiquePoids"),
                JsonTreeParsers.listTypeOf(HistoriquePoidsEntree::class.java)
            ),
            changementsObjectif = JsonTreeParsers.parseList(
                JsonTreeParsers.pick(obj, "changementsObjectif", "objectifs", "changements",
                    "historiquelObjectif", "historiqueObjectif", "objectifChangements"),
                JsonTreeParsers.listTypeOf(ChangementObjectifDto::class.java)
            ),
            activites = JsonTreeParsers.parseList(
                JsonTreeParsers.pick(obj, "activites", "liste", "contenu"),
                JsonTreeParsers.listTypeOf(ActiviteDto::class.java)
            )
        )
    }

    // ── US38 : comparaison de deux périodes ─────────────────────────────────

    suspend fun fetchComparaison(
        p1debut: String, p1fin: String, p2debut: String, p2fin: String
    ): Resource<ComparaisonBundle> {
        return try {
            val response = api.getComparaison(p1debut, p1fin, p2debut, p2fin)
            if (response.isSuccessful) {
                Resource.Success(parseComparaison(response.body()))
            } else {
                NetworkErrorParser.toHttpError(response, "Impossible de charger la comparaison.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    private fun parseComparaison(root: JsonElement?): ComparaisonBundle {
        if (root == null || !root.isJsonObject) return ComparaisonBundle()
        val obj: JsonObject = root.asJsonObject

        return ComparaisonBundle(
            periode1 = JsonTreeParsers.parseOne(
                JsonTreeParsers.pick(obj, "periode1", "p1", "resume1", "premiere"),
                ComparaisonResume::class.java
            ),
            periode2 = JsonTreeParsers.parseOne(
                JsonTreeParsers.pick(obj, "periode2", "p2", "resume2", "seconde"),
                ComparaisonResume::class.java
            )
        )
    }
}
