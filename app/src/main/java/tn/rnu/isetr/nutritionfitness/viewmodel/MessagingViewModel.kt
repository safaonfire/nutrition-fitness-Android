package tn.rnu.isetr.nutritionfitness.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.local.SavedProContact
import tn.rnu.isetr.nutritionfitness.data.remote.ConversationResume
import tn.rnu.isetr.nutritionfitness.data.remote.MessageDto
import tn.rnu.isetr.nutritionfitness.data.repository.MessagingRepository
import tn.rnu.isetr.nutritionfitness.model.Resource

class MessagingViewModel(
    private val repository: MessagingRepository
) : ViewModel() {

    private val _conversationsState = MutableLiveData<Resource<List<ConversationResume>>?>()
    val conversationsState: LiveData<Resource<List<ConversationResume>>?> = _conversationsState

    private val _totalUnreadCount = MutableLiveData(0)
    val totalUnreadCount: LiveData<Int> = _totalUnreadCount

    private val _addProState = MutableLiveData<Resource<SavedProContact>?>()
    val addProState: LiveData<Resource<SavedProContact>?> = _addProState

    private val _messagesState = MutableLiveData<Resource<List<MessageDto>>?>()
    val messagesState: LiveData<Resource<List<MessageDto>>?> = _messagesState

    private val _sendState = MutableLiveData<Resource<MessageDto>?>()
    val sendState: LiveData<Resource<MessageDto>?> = _sendState

    fun loadConversations() {
        _conversationsState.value = Resource.Loading
        viewModelScope.launch {
            val result = repository.loadConversations()
            _conversationsState.value = result
            if (result is Resource.Success) {
                _totalUnreadCount.value = result.data.sumOf { it.nonLus.coerceAtLeast(0) }
            }
        }
    }

    fun refreshUnreadBadge() {
        viewModelScope.launch {
            _totalUnreadCount.value = repository.fetchTotalUnreadCount()
        }
    }

    fun addProfessional(proId: Int, proNom: String, proType: String) {
        _addProState.value = Resource.Loading
        viewModelScope.launch {
            val result = repository.addProfessional(proId, proNom, proType)
            _addProState.value = result
            if (result is Resource.Success) {
                loadConversations()
            }
        }
    }

    fun removeProfessional(proId: Int) {
        repository.removeProfessional(proId)
        loadConversations()
    }

    fun loadConversation(proId: Int, silent: Boolean = false) {
        if (!silent) {
            _messagesState.value = Resource.Loading
        }
        viewModelScope.launch {
            val result = repository.getConversation(proId)
            when (result) {
                is Resource.Success -> _messagesState.value = result
                is Resource.Error -> {
                    if (!silent || result.isUnauthorized) {
                        _messagesState.value = result
                    }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun markAsRead(proId: Int) {
        viewModelScope.launch {
            repository.markAsRead(proId)
            refreshUnreadBadge()
        }
    }

    fun sendMessage(proId: Int, content: String) {
        _sendState.value = Resource.Loading
        viewModelScope.launch {
            val result = repository.sendMessage(proId, content)
            _sendState.value = result
            if (result is Resource.Success) {
                val current = (_messagesState.value as? Resource.Success)?.data.orEmpty()
                _messagesState.value = Resource.Success(current + result.data)
            }
        }
    }

    fun clearAddProState() { _addProState.value = null }
    fun clearSendState() { _sendState.value = null }
}
