package tn.rnu.isetr.nutritionfitness.ui

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import tn.rnu.isetr.nutritionfitness.ChatActivity
import tn.rnu.isetr.nutritionfitness.NutriFitApplication
import tn.rnu.isetr.nutritionfitness.R
import tn.rnu.isetr.nutritionfitness.data.remote.ConversationResume
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.MessagingViewModel

class ConversationsFragment : Fragment() {

    private val messagingViewModel: MessagingViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }
    private val authViewModel: AuthViewModel by activityViewModels {
        (requireActivity().application as NutriFitApplication).viewModelFactory
    }

    private lateinit var loadingState: View
    private lateinit var errorState: View
    private lateinit var errorText: TextView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyState: View
    private lateinit var adapter: ConversationAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_conversations, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadingState = view.findViewById(R.id.convLoadingState)
        errorState = view.findViewById(R.id.convErrorState)
        errorText = view.findViewById(R.id.convErrorText)
        swipeRefresh = view.findViewById(R.id.convSwipeRefresh)
        recyclerView = view.findViewById(R.id.convRecyclerView)
        emptyState = view.findViewById(R.id.convEmptyState)

        adapter = ConversationAdapter(
            onClick = { conv -> openChat(conv) },
            onLongClick = { conv -> confirmRemove(conv) }
        )
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        swipeRefresh.setColorSchemeColors(0xFF194130.toInt(), 0xFF39795A.toInt())
        swipeRefresh.setOnRefreshListener { messagingViewModel.loadConversations() }

        view.findViewById<Button>(R.id.convAddProButton).setOnClickListener { showAddProDialog() }
        view.findViewById<Button>(R.id.convEmptyAddBtn).setOnClickListener { showAddProDialog() }
        view.findViewById<Button>(R.id.convRetryButton).setOnClickListener {
            messagingViewModel.loadConversations()
        }

        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        messagingViewModel.loadConversations()
    }

    private fun observeViewModel() {
        messagingViewModel.conversationsState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is Resource.Loading -> {
                    if (!swipeRefresh.isRefreshing) {
                        loadingState.visibility = View.VISIBLE
                        swipeRefresh.visibility = View.GONE
                    }
                    errorState.visibility = View.GONE
                }
                is Resource.Success -> {
                    swipeRefresh.isRefreshing = false
                    loadingState.visibility = View.GONE
                    errorState.visibility = View.GONE
                    swipeRefresh.visibility = View.VISIBLE

                    val list = state.data
                    adapter.submitList(list)
                    emptyState.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
                    recyclerView.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
                }
                is Resource.Error -> {
                    swipeRefresh.isRefreshing = false
                    loadingState.visibility = View.GONE
                    if (state.isUnauthorized) {
                        Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        authViewModel.invalidateLocalSession()
                        return@observe
                    }
                    swipeRefresh.visibility = View.GONE
                    errorState.visibility = View.VISIBLE
                    errorText.text = state.message
                }
                null -> Unit
            }
        }

        messagingViewModel.addProState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is Resource.Success -> {
                    Toast.makeText(
                        requireContext(),
                        "${state.data.proNom} ajouté(e) à vos conversations.",
                        Toast.LENGTH_SHORT
                    ).show()
                    messagingViewModel.clearAddProState()
                }
                is Resource.Error -> {
                    if (state.isUnauthorized) {
                        Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                        authViewModel.invalidateLocalSession()
                    } else {
                        Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                    }
                    messagingViewModel.clearAddProState()
                }
                else -> Unit
            }
        }
    }

    private fun openChat(conv: ConversationResume) {
        val intent = Intent(requireContext(), ChatActivity::class.java).apply {
            putExtra(ChatActivity.EXTRA_PRO_ID, conv.proId)
            putExtra(ChatActivity.EXTRA_PRO_NAME, conv.proNom)
            putExtra(ChatActivity.EXTRA_PRO_TYPE, conv.proType)
        }
        startActivity(intent)
    }

    private fun showAddProDialog() {
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_add_pro, null)
        val idInput = dialogView.findViewById<EditText>(R.id.dialogProIdInput)
        val nameInput = dialogView.findViewById<EditText>(R.id.dialogProNameInput)
        val typeSpinner = dialogView.findViewById<Spinner>(R.id.dialogProTypeSpinner)

        val roles = listOf("Nutritionniste", "Coach")
        typeSpinner.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            roles
        )

        AlertDialog.Builder(requireContext())
            .setTitle("Ajouter un professionnel")
            .setView(dialogView)
            .setPositiveButton("Ajouter") { _, _ ->
                val proId = idInput.text.toString().trim().toIntOrNull()
                if (proId == null || proId <= 0) {
                    Toast.makeText(
                        requireContext(),
                        "Veuillez saisir un identifiant numérique valide.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setPositiveButton
                }
                val proName = nameInput.text.toString().trim()
                val proType = if (typeSpinner.selectedItemPosition == 1) "coach" else "nutritionniste"
                messagingViewModel.addProfessional(proId, proName, proType)
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun confirmRemove(conv: ConversationResume) {
        AlertDialog.Builder(requireContext())
            .setTitle("Retirer de la liste")
            .setMessage("Retirer ${conv.proNom} de votre liste locale de conversations ? (L'historique sur le serveur est conservé.)")
            .setPositiveButton("Retirer") { _, _ ->
                messagingViewModel.removeProfessional(conv.proId)
            }
            .setNegativeButton("Annuler", null)
            .show()
    }
}
