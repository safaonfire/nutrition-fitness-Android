package tn.rnu.isetr.nutritionfitness.data.repository

import tn.rnu.isetr.nutritionfitness.data.local.MessagingContactsSource
import tn.rnu.isetr.nutritionfitness.data.local.SavedProContact
import tn.rnu.isetr.nutritionfitness.data.remote.ApiService
import tn.rnu.isetr.nutritionfitness.data.remote.ConversationResume
import tn.rnu.isetr.nutritionfitness.data.remote.EnvoyerMessageRequest
import tn.rnu.isetr.nutritionfitness.data.remote.MessageDto
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * Repository dédié à la messagerie Client <-> Professionnel (nutritionniste / coach).
 */
class MessagingRepository(
    private val api: ApiService,
    private val contactsStore: MessagingContactsSource
) {

    suspend fun loadConversations(): Resource<List<ConversationResume>> {
        val prosResult = discoverProfessionals()
        if (prosResult is Resource.Error) return prosResult
        val pros = (prosResult as Resource.Success).data

        val resumes = mutableListOf<ConversationResume>()
        for (pro in pros) {
            var nonLus = 0
            var unreadLoaded = false
            try {
                val unreadResp = api.getNonLus(pro.proId)
                if (unreadResp.isSuccessful) {
                    nonLus = unreadResp.body()?.nonLus ?: 0
                    unreadLoaded = true
                } else if (unreadResp.code() == 401) {
                    return NetworkErrorParser.toHttpError(unreadResp)
                }
            } catch (_: Exception) {
                // On garde le fallback ci-dessous
            }

            var dernierMessage: String? = null
            var dateDernier: String? = null
            try {
                val msgResp = api.getConversation(pro.proId)
                if (msgResp.isSuccessful) {
                    val messages = msgResp.body().orEmpty()
                    val last = messages.lastOrNull()
                    dernierMessage = last?.contenu
                    dateDernier = last?.dateEnvoi
                    if (!unreadLoaded) {
                        nonLus = messages.count { it.expediteur.equals("PRO", ignoreCase = true) && !it.lu }
                    }
                } else if (msgResp.code() == 401) {
                    return NetworkErrorParser.toHttpError(msgResp)
                }
            } catch (_: Exception) {
                // On affiche au moins l'entrée de conversation
            }

            resumes += ConversationResume(
                proId = pro.proId,
                proNom = pro.proNom,
                proType = pro.proType,
                nonLus = nonLus,
                dernierMessage = dernierMessage,
                dateDernier = dateDernier
            )
        }

        val sorted = resumes.sortedWith(
            compareByDescending<ConversationResume> { it.nonLus }
                .thenByDescending { it.dateDernier.orEmpty() }
                .thenBy { it.proNom.lowercase() }
        )
        return Resource.Success(sorted)
    }

    suspend fun fetchTotalUnreadCount(): Int {
        val prosResult = discoverProfessionals()
        if (prosResult !is Resource.Success) return 0
        var total = 0
        for (pro in prosResult.data) {
            try {
                val resp = api.getNonLus(pro.proId)
                if (resp.isSuccessful) {
                    total += (resp.body()?.nonLus ?: 0).coerceAtLeast(0)
                }
            } catch (_: Exception) {
                // Ignore transient errors for badge polling
            }
        }
        return total
    }

    suspend fun addProfessional(
        proId: Int,
        proNom: String,
        proType: String
    ): Resource<SavedProContact> {
        if (proId <= 0) {
            return Resource.Error("Identifiant du professionnel invalide.")
        }
        return try {
            val checkResp = api.getNonLus(proId)
            when {
                checkResp.isSuccessful -> {
                    val normalizedType = normalizeProType(proType)
                    val cleanName = proNom.trim().ifBlank {
                        if (normalizedType == "coach") "Coach #$proId" else "Nutritionniste #$proId"
                    }
                    val contact = SavedProContact(
                        proId = proId,
                        proNom = cleanName,
                        proType = normalizedType
                    )
                    contactsStore.saveContact(contact)
                    Resource.Success(contact)
                }
                checkResp.code() == 404 -> Resource.Error("Professionnel introuvable (ID $proId).")
                else -> NetworkErrorParser.toHttpError(
                    checkResp,
                    fallback = "Impossible de vérifier ce professionnel."
                )
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    fun removeProfessional(proId: Int) {
        contactsStore.removeContact(proId)
    }

    suspend fun getConversation(proId: Int): Resource<List<MessageDto>> {
        return try {
            val response = api.getConversation(proId)
            when {
                response.isSuccessful -> Resource.Success(response.body().orEmpty())
                response.code() == 404 -> Resource.Error("Professionnel introuvable.")
                else -> NetworkErrorParser.toHttpError(
                    response,
                    fallback = "Impossible de charger les messages."
                )
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun sendMessage(proId: Int, rawContent: String): Resource<MessageDto> {
        val content = rawContent.trim()
        if (content.isBlank()) {
            return Resource.Error("Le message ne peut pas être vide.")
        }
        if (content.length > MAX_MESSAGE_LENGTH) {
            return Resource.Error("Le message ne peut pas dépasser $MAX_MESSAGE_LENGTH caractères.")
        }
        return try {
            val response = api.envoyerMessage(proId, EnvoyerMessageRequest(content))
            when {
                response.isSuccessful -> {
                    val created = response.body()
                    if (created != null) {
                        Resource.Success(created)
                    } else {
                        Resource.Error("Réponse vide du serveur.")
                    }
                }
                response.code() == 404 -> Resource.Error("Professionnel introuvable.")
                else -> NetworkErrorParser.toHttpError(
                    response,
                    fallback = "Échec de l'envoi du message."
                )
            }
        } catch (e: Exception) {
            NetworkErrorParser.toExceptionError(e)
        }
    }

    suspend fun markAsRead(proId: Int) {
        try {
            api.marquerLus(proId)
        } catch (_: Exception) {
            // Optionnel côté backend : ignoré silencieusement si non déployé
        }
    }

    private suspend fun discoverProfessionals(): Resource<List<SavedProContact>> {
        val byId = linkedMapOf<Int, SavedProContact>()

        // 1. Contacts déjà enregistrés localement
        for (c in contactsStore.getContacts()) {
            byId[c.proId] = c
        }

        // 2. Endpoint backend dédié s'il est disponible
        try {
            val prosResp = api.getMesProfessionnels()
            if (prosResp.isSuccessful) {
                for (dto in prosResp.body().orEmpty()) {
                    val pid = dto.id ?: dto.proId ?: continue
                    if (pid <= 0) continue
                    val fullName = listOfNotNull(dto.prenom, dto.nom)
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .ifBlank { byId[pid]?.proNom ?: "Professionnel #$pid" }
                    val proType = normalizeProType(dto.type ?: dto.role ?: dto.specialite ?: byId[pid]?.proType.orEmpty())
                    val contact = SavedProContact(proId = pid, proNom = fullName, proType = proType)
                    byId[pid] = contact
                    contactsStore.saveContact(contact)
                }
            } else if (prosResp.code() == 401) {
                return NetworkErrorParser.toHttpError(prosResp)
            }
        } catch (_: Exception) {
            // Fallback sur le plan nutritionnel et les contacts locaux
        }

        // 3. Fallback : nutritionniste issu du plan nutritionnel actif (GET /api/clients/plan)
        try {
            val planResp = api.getMonPlanNutritionnel()
            if (planResp.isSuccessful) {
                val nutri = planResp.body()?.nutritionniste
                val pid = nutri?.id
                if (pid != null && pid > 0) {
                    val fullName = listOfNotNull(nutri.prenom, nutri.nom)
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                        .ifBlank { byId[pid]?.proNom ?: "Nutritionniste #$pid" }
                    val contact = SavedProContact(proId = pid, proNom = fullName, proType = "nutritionniste")
                    byId[pid] = contact
                    contactsStore.saveContact(contact)
                }
            } else if (planResp.code() == 401) {
                return NetworkErrorParser.toHttpError(planResp)
            }
        } catch (_: Exception) {
            // Ignore si le plan n'est pas disponible
        }

        return Resource.Success(byId.values.toList())
    }

    private fun normalizeProType(raw: String): String {
        val lower = raw.trim().lowercase()
        return when {
            lower.contains("coach") -> "coach"
            lower.contains("nutri") -> "nutritionniste"
            lower.isBlank() -> "nutritionniste"
            else -> lower
        }
    }

    companion object {
        const val MAX_MESSAGE_LENGTH = 2000
    }
}
