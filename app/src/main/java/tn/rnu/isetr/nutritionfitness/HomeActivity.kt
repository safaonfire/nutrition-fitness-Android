package tn.rnu.isetr.nutritionfitness

import android.animation.ObjectAnimator
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import tn.rnu.isetr.nutritionfitness.model.Resource
import tn.rnu.isetr.nutritionfitness.ui.ConversationsFragment
import tn.rnu.isetr.nutritionfitness.ui.ComparaisonFragment
import tn.rnu.isetr.nutritionfitness.ui.ExercicesCatalogueFragment
import tn.rnu.isetr.nutritionfitness.ui.ActivitesJournalFragment
import tn.rnu.isetr.nutritionfitness.ui.AnalyzeFoodFragment
import tn.rnu.isetr.nutritionfitness.ui.ScanHistoryFragment
import tn.rnu.isetr.nutritionfitness.ui.StatistiquesFragment
import tn.rnu.isetr.nutritionfitness.ui.HistoriqueFragment
import tn.rnu.isetr.nutritionfitness.ui.HealthTrackingFragment
import tn.rnu.isetr.nutritionfitness.ui.ObjectifsFragment
import tn.rnu.isetr.nutritionfitness.ui.PlanNutritionnelFragment
import tn.rnu.isetr.nutritionfitness.ui.ProfilPersonnelFragment
import tn.rnu.isetr.nutritionfitness.ui.ProfilPhysiqueFragment
import tn.rnu.isetr.nutritionfitness.ui.SeancesFragment
import tn.rnu.isetr.nutritionfitness.ui.WelcomeFragment
import tn.rnu.isetr.nutritionfitness.viewmodel.AuthViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.MessagingViewModel
import tn.rnu.isetr.nutritionfitness.viewmodel.ProfileViewModel

class HomeActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var drawerPanel: LinearLayout
    private lateinit var subMenuProfil: LinearLayout
    private lateinit var arrowProfil: ImageView
    private lateinit var drawerUserName: TextView
    private lateinit var drawerUnreadBadge: TextView
    private var toolbarChatBadge: TextView? = null

    private val authViewModel: AuthViewModel by viewModels {
        (application as NutriFitApplication).viewModelFactory
    }
    private val profileViewModel: ProfileViewModel by viewModels {
        (application as NutriFitApplication).viewModelFactory
    }
    private val messagingViewModel: MessagingViewModel by viewModels {
        (application as NutriFitApplication).viewModelFactory
    }

    private var hasNavigatedToLogin = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        // ── Toolbar / ActionBar ──────────────────────────────────────────
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Nutrition & Fitness"

        drawerLayout      = findViewById(R.id.drawerLayout)
        subMenuProfil     = findViewById(R.id.subMenuProfil)
        arrowProfil       = findViewById(R.id.arrowProfil)
        drawerUserName    = findViewById(R.id.drawerUserName)
        drawerPanel       = findViewById(R.id.drawerPanel)
        drawerUnreadBadge = findViewById(R.id.drawerUnreadBadge)

        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.drawer_open, R.string.drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        drawerLayout.post {
            val half = resources.displayMetrics.widthPixels / 2
            val lp = drawerPanel.layoutParams as DrawerLayout.LayoutParams
            lp.width = half
            drawerPanel.layoutParams = lp
        }

        // Pré-affichage initial depuis l'Intent en attendant l'émission Room
        val intentNom = intent.getStringExtra("nom").orEmpty()
        val intentPrenom = intent.getStringExtra("prenom").orEmpty()
        updateDrawerHeader(intentPrenom, intentNom)

        // ── Observation réactive MVVM ────────────────────────────────────
        observeViewModels()
        profileViewModel.refreshProfile()

        // ── Drawer menu listeners ────────────────────────────────────────
        findViewById<LinearLayout>(R.id.menuItemProfil).setOnClickListener { toggleSubMenu() }

        findViewById<TextView>(R.id.menuProfilPersonnel).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            showFragment(ProfilPersonnelFragment())
        }
        findViewById<TextView>(R.id.menuProfilPhysique).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            showFragment(ProfilPhysiqueFragment())
        }
        findViewById<TextView>(R.id.menuObjectifs).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            showFragment(ObjectifsFragment())
        }
        findViewById<LinearLayout>(R.id.menuItemNutritionPlan).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToNutritionPlan()
        }
        findViewById<LinearLayout>(R.id.menuItemAnalyzeFood).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToAnalyzeFood()
        }
        findViewById<LinearLayout>(R.id.menuItemScanHistory).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToScanHistory()
        }
        findViewById<LinearLayout>(R.id.menuItemSeances).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToSeances()
        }
        findViewById<LinearLayout>(R.id.menuItemExercices).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToExercices()
        }
        findViewById<LinearLayout>(R.id.menuItemActivites).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToActivites()
        }
        findViewById<LinearLayout>(R.id.menuItemStatistiques).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToStatistiques()
        }
        findViewById<LinearLayout>(R.id.menuItemHistorique).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToHistorique()
        }
        findViewById<LinearLayout>(R.id.menuItemHealthTracking).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToHealthTracking()
        }
        findViewById<LinearLayout>(R.id.menuItemMessages).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            navigateToMessages()
        }
        findViewById<LinearLayout>(R.id.menuItemLogout).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            authViewModel.logout()
        }
        findViewById<LinearLayout>(R.id.menuItemDeleteAccount).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            confirmDeleteAccount()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        if (savedInstanceState == null) {
            showFragment(WelcomeFragment())
        }
    }

    override fun onResume() {
        super.onResume()
        messagingViewModel.refreshUnreadBadge()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_home_toolbar, menu)
        val item = menu.findItem(R.id.action_messages)
        val actionView = item?.actionView
        toolbarChatBadge = actionView?.findViewById(R.id.toolbarChatBadge)
        actionView?.setOnClickListener {
            navigateToMessages()
        }
        updateUnreadBadges(messagingViewModel.totalUnreadCount.value ?: 0)
        return true
    }

    private fun observeViewModels() {
        authViewModel.authenticatedUser.observe(this) { user ->
            if (user == null || !user.isAuthenticated) {
                navigateToLogin()
            } else {
                updateDrawerHeader(user.prenom, user.nom)
            }
        }

        profileViewModel.loadState.observe(this) { state ->
            if (state is Resource.Error && state.isUnauthorized) {
                Toast.makeText(this, state.message, Toast.LENGTH_LONG).show()
                authViewModel.invalidateLocalSession()
            }
        }

        authViewModel.deleteAccountState.observe(this) { state ->
            when (state) {
                is Resource.Success -> {
                    authViewModel.clearDeleteAccountState()
                    navigateToLogin()
                }
                is Resource.Error -> {
                    Toast.makeText(this, state.message, Toast.LENGTH_LONG).show()
                    authViewModel.clearDeleteAccountState()
                    if (state.isUnauthorized) authViewModel.invalidateLocalSession()
                }
                else -> Unit
            }
        }

        authViewModel.logoutState.observe(this) { state ->
            if (state is Resource.Success) {
                authViewModel.clearLogoutState()
                navigateToLogin()
            }
        }

        messagingViewModel.totalUnreadCount.observe(this) { count ->
            updateUnreadBadges(count ?: 0)
        }
    }

    private fun updateUnreadBadges(count: Int) {
        val label = if (count > 99) "99+" else count.toString()
        listOfNotNull(toolbarChatBadge, drawerUnreadBadge).forEach { badge ->
            if (count > 0) {
                badge.visibility = View.VISIBLE
                badge.text = label
            } else {
                badge.visibility = View.GONE
            }
        }
    }

    fun navigateToWelcome() {
        showFragment(WelcomeFragment())
    }

    fun navigateToNutritionPlan() {
        showFragment(PlanNutritionnelFragment())
    }

    fun navigateToAnalyzeFood() {
        showFragment(AnalyzeFoodFragment())
    }

    fun navigateToScanHistory() {
        showFragment(ScanHistoryFragment())
    }

    fun navigateToSeances() {
        showFragment(SeancesFragment())
    }

    fun navigateToExercices() {
        showFragment(ExercicesCatalogueFragment())
    }

    fun navigateToActivites() {
        showFragment(ActivitesJournalFragment())
    }

    fun navigateToStatistiques() {
        showFragment(StatistiquesFragment())
    }

    fun navigateToHistorique() {
        showFragment(HistoriqueFragment())
    }

    fun navigateToComparaison() {
        showFragment(ComparaisonFragment())
    }

    fun navigateToHealthTracking() {
        showFragment(HealthTrackingFragment())
    }

    fun navigateToMessages() {
        showFragment(ConversationsFragment())
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.contentFrame, fragment)
            .commit()
    }

    private fun updateDrawerHeader(prenom: String, nom: String) {
        val name = listOf(prenom, nom).filter { it.isNotBlank() }.joinToString(" ")
        drawerUserName.text = if (name.isNotBlank()) name else "Profil"
    }

    private fun toggleSubMenu() {
        if (subMenuProfil.visibility == View.GONE) {
            subMenuProfil.visibility = View.VISIBLE
            ObjectAnimator.ofFloat(arrowProfil, "rotation", 0f, 180f).setDuration(200).start()
        } else {
            subMenuProfil.visibility = View.GONE
            ObjectAnimator.ofFloat(arrowProfil, "rotation", 180f, 0f).setDuration(200).start()
        }
    }

    private fun confirmDeleteAccount() {
        AlertDialog.Builder(this)
            .setTitle("Supprimer le compte")
            .setMessage("Êtes-vous sûr de vouloir supprimer définitivement votre compte ? Cette action est irréversible.")
            .setPositiveButton("Supprimer") { _, _ -> authViewModel.deleteAccount() }
            .setNegativeButton("Annuler", null)
            .setCancelable(true)
            .show()
            .apply {
                getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(0xFFB3261E.toInt())
            }
    }

    private fun navigateToLogin() {
        if (hasNavigatedToLogin) return
        hasNavigatedToLogin = true
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }
}
