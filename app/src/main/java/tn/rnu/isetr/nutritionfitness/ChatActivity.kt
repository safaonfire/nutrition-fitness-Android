package tn.rnu.isetr.nutritionfitness

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import tn.rnu.isetr.nutritionfitness.data.repository.MessagingRepository
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.ui.MessageAdapter
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.MessagingViewModel

class ChatActivity : AppCompatActivity() {

    private val messagingViewModel: MessagingViewModel by viewModels {
        (application as NutriFitApplication).viewModelFactory
    }
    private val authViewModel: AuthViewModel by viewModels {
        (application as NutriFitApplication).viewModelFactory
    }

    private lateinit var recyclerView: RecyclerView
    private lateinit var loadingView: ProgressBar
    private lateinit var emptyText: TextView
    private lateinit var statusText: TextView
    private lateinit var messageInput: EditText
    private lateinit var sendButton: Button
    private lateinit var charCounter: TextView
    private lateinit var adapter: MessageAdapter

    private var proId: Int = -1
    private var lastMessageCount = 0
    private var initialLoadDone = false
    private var pollingJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chat)

        proId = intent.getIntExtra(EXTRA_PRO_ID, -1)
        val proName = intent.getStringExtra(EXTRA_PRO_NAME).orEmpty().ifBlank { "Professionnel #$proId" }
        val proType = intent.getStringExtra(EXTRA_PRO_TYPE).orEmpty()

        val toolbar = findViewById<Toolbar>(R.id.chatToolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = proName
            subtitle = if (proType.equals("coach", ignoreCase = true)) {
                "💪 Coach sportif"
            } else {
                "🥗 Nutritionniste"
            }
        }
        toolbar.setNavigationOnClickListener { finish() }

        recyclerView = findViewById(R.id.chatRecyclerView)
        loadingView  = findViewById(R.id.chatLoading)
        emptyText    = findViewById(R.id.chatEmptyText)
        statusText   = findViewById(R.id.chatStatusText)
        messageInput = findViewById(R.id.chatMessageInput)
        sendButton   = findViewById(R.id.chatSendButton)
        charCounter  = findViewById(R.id.chatCharCounter)

        if (proId <= 0) {
            Toast.makeText(this, "Professionnel invalide.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        adapter = MessageAdapter()
        val layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        recyclerView.layoutManager = layoutManager
        recyclerView.adapter = adapter

        setupComposer()
        observeViewModel()

        messagingViewModel.loadConversation(proId, silent = false)
        messagingViewModel.markAsRead(proId)
    }

    override fun onStart() {
        super.onStart()
        if (proId > 0) {
            pollingJob?.cancel()
            pollingJob = lifecycleScope.launch {
                while (isActive) {
                    delay(POLLING_INTERVAL_MS)
                    messagingViewModel.loadConversation(proId, silent = true)
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun setupComposer() {
        messageInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val len = s?.length ?: 0
                charCounter.text = "$len / ${MessagingRepository.MAX_MESSAGE_LENGTH}"
                charCounter.setTextColor(
                    if (len > MessagingRepository.MAX_MESSAGE_LENGTH) 0xFFB3261E.toInt()
                    else 0xFF7D8C83.toInt()
                )
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        sendButton.setOnClickListener {
            val content = messageInput.text.toString().trim()
            if (content.isBlank()) {
                showError("Le message ne peut pas être vide.")
                return@setOnClickListener
            }
            if (content.length > MessagingRepository.MAX_MESSAGE_LENGTH) {
                showError("Le message ne peut pas dépasser ${MessagingRepository.MAX_MESSAGE_LENGTH} caractères.")
                return@setOnClickListener
            }
            statusText.visibility = View.GONE
            messagingViewModel.sendMessage(proId, content)
        }
    }

    private fun observeViewModel() {
        messagingViewModel.messagesState.observe(this) { state ->
            when (state) {
                is Resource.Loading -> {
                    loadingView.visibility = View.VISIBLE
                    statusText.visibility = View.GONE
                }
                is Resource.Success -> {
                    loadingView.visibility = View.GONE
                    statusText.visibility = View.GONE
                    val messages = state.data
                    adapter.submitList(messages)
                    emptyText.visibility = if (messages.isEmpty()) View.VISIBLE else View.GONE

                    if (messages.isNotEmpty() && (!initialLoadDone || messages.size > lastMessageCount)) {
                        recyclerView.scrollToPosition(messages.size - 1)
                    }
                    initialLoadDone = true
                    lastMessageCount = messages.size
                }
                is Resource.Error -> {
                    loadingView.visibility = View.GONE
                    if (state.isUnauthorized) {
                        Toast.makeText(this, state.message, Toast.LENGTH_LONG).show()
                        authViewModel.invalidateLocalSession()
                        finish()
                        return@observe
                    }
                    showError(state.message)
                }
                null -> Unit
            }
        }

        messagingViewModel.sendState.observe(this) { state ->
            when (state) {
                is Resource.Loading -> {
                    sendButton.isEnabled = false
                }
                is Resource.Success -> {
                    sendButton.isEnabled = true
                    messageInput.text.clear()
                    statusText.visibility = View.GONE
                    messagingViewModel.clearSendState()
                    if (adapter.itemCount > 0) {
                        recyclerView.smoothScrollToPosition(adapter.itemCount - 1)
                    }
                }
                is Resource.Error -> {
                    sendButton.isEnabled = true
                    if (state.isUnauthorized) {
                        Toast.makeText(this, state.message, Toast.LENGTH_LONG).show()
                        authViewModel.invalidateLocalSession()
                        finish()
                    } else {
                        showError(state.message)
                    }
                    messagingViewModel.clearSendState()
                }
                null -> Unit
            }
        }
    }

    private fun showError(msg: String) {
        statusText.text = msg
        statusText.visibility = View.VISIBLE
    }

    companion object {
        const val EXTRA_PRO_ID = "extra_pro_id"
        const val EXTRA_PRO_NAME = "extra_pro_name"
        const val EXTRA_PRO_TYPE = "extra_pro_type"
        private const val POLLING_INTERVAL_MS = 10_000L
    }
}
