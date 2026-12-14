package tn.rnu.isetr.nutritionfitness.data.repository

import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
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
 *  - US37 : saisie de poids, courbe poids, barres calories, écran consolidé
 *  - US38 : historique consolidé + comparaison de deux périodes
 *
 * Aucune calorie n'est calculée côté mobile : le backend fournit
 * totalCalories et les points date/calories.
 */
class StatsRepository(private val api: ApiService) {

    // ── US37 : saisie de poids (201) ────────────────────────────────────────

    suspend fun addPoids(poids: Double, dateIso: String?, note: String?): Resource<Unit> {
        return try {
            val response = api.addPoids(PoidsRequest(poids = poids, date = dateIso, note = note))
            if (response.isSuccessful) Resource.Success(Unit)
            else JsonTreeParsers.httpError(response, "Échec de l'enregistrement du poids.")
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    // ── US37 : écran statistiques consolidé ─────────────────────────────────

    suspend fun fetchStatistiques(jours: Int): Resource<StatistiquesBundle> {
        return try {
            val response = api.getStatistiques(jours)
            if (response.isSuccessful) {
                val root = response.body()
                if (root == null || !root.isJsonObject) {
                    Resource.Success(StatistiquesBundle())
                } else {
                    val obj = root.asJsonObject
                    Resource.Success(
                        StatistiquesBundle(
                            objectif = obj.pickString("objectif"),
                            poidsActuel = obj.pickDouble("poidsActuel", "poidsCourant", "poidsActuelKg"),
                            courbePoids = JsonTreeParsers.parseListElement(
                                obj.pick("courbePoids", "courbe", "pointsPoids", "poids", "pesees"),
                                object : TypeToken<List<PoidsPointDto>>() {}
                            ),
                            barresCalories = JsonTreeParsers.parseListElement(
                                obj.pick("barresCalories", "barres", "pointsCalories", "calories"),
                                object : TypeToken<List<CaloriesPointDto>>() {}
                            ),
                            totalMinutes = obj.pickInt("totalMinutes", "minutesTotales"),
                            totalCalories = obj.pickInt("totalCalories", "caloriesTotales")
                        )
                    )
                }
            } else {
                JsonTreeParsers.httpError(response, "Impossible de charger vos statistiques.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    // ── US38 : historique consolidé ─────────────────────────────────────────

    suspend fun fetchHistorique(debut: String?, fin: String?): Resource<HistoriqueBundle> {
        return try {
            val response = api.getHistorique(
                debut = debut?.takeIf { it.isNotBlank() },
                fin = fin?.takeIf { it.isNotBlank() }
            )
            if (response.isSuccessful) {
                val root = response.body()
                if (root == null || !root.isJsonObject) {
                    Resource.Success(HistoriqueBundle())
                } else {
                    val obj = root.asJsonObject
                    Resource.Success(
                        HistoriqueBundle(
                            poids = JsonTreeParsers.parseListElement(
                                obj.pick("poids", "pesees", "historiquePoids"),
                                object : TypeToken<List<HistoriquePoidsEntree>>() {}
                            ),
                            changementsObjectif = JsonTreeParsers.parseListElement(
                                obj.pick("changementsObjectif", "objectifs", "changements"),
                                object : TypeToken<List<ChangementObjectifDto>>() {}
                            ),
                            activites = JsonTreeParsers.parseListElement(
                                obj.pick("activites", "liste", "contenu"),
                                object : TypeToken<List<ActiviteDto>>() {}
                            )
                        )
                    )
                }
            } else {
                JsonTreeParsers.httpError(response, "Impossible de charger votre historique.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    // ── US38 : comparaison de deux périodes ─────────────────────────────────

    suspend fun fetchComparaison(
        p1debut: String, p1fin: String, p2debut: String, p2fin: String
    ): Resource<ComparaisonBundle> {
        return try {
            val response = api.getComparaison(p1debut, p1fin, p2debut, p2fin)
            if (response.isSuccessful) {
                val root = response.body()
                if (root == null || !root.isJsonObject) {
                    Resource.Success(ComparaisonBundle())
                } else {
                    val obj = root.asJsonObject
                    Resource.Success(
                        ComparaisonBundle(
                            periode1 = JsonTreeParsers.parseBody(
                                obj.pick("periode1", "p1", "resume1", "premiere"),
                                ComparaisonResume::class.java
                            ),
                            periode2 = JsonTreeParsers.parseBody(
                                obj.pick("periode2", "p2", "resume2", "seconde"),
                                ComparaisonResume::class.java
                            )
                        )
                    )
                }
            } else {
                JsonTreeParsers.httpError(response, "Impossible de charger la comparaison.")
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }
}
