package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.authStateFlow
import com.example.data.firebase.CyberRepository
import com.example.security.configureAppCheck
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.LearnScreen
import com.example.ui.screens.MentorScreen
import com.example.ui.screens.MissionWorkspaceScreen
import com.example.ui.screens.MissionsDashboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.CyberLabTheme
import com.example.ui.viewmodel.CyberLabViewModel
import com.example.ui.viewmodel.MentorViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object CyberRoutes {
    const val MISSIONS = "missions"
    const val LEARN = "learn"
    const val MENTOR = "mentor"
    const val PROFILE = "profile"
    const val WORKSPACE = "workspace"
}

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
)

private val MAIN_TABS = listOf(
    NavTab(CyberRoutes.MISSIONS, R.string.nav_missions, Icons.Default.Terminal),
    NavTab(CyberRoutes.LEARN, R.string.nav_learn, Icons.AutoMirrored.Filled.MenuBook),
    NavTab(CyberRoutes.MENTOR, R.string.nav_mentor, Icons.Default.AutoAwesome),
    NavTab(CyberRoutes.PROFILE, R.string.nav_profile, Icons.Default.MilitaryTech)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            CyberLabTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedCyberLabApp(
                currentUserId = user.uid,
                displayName = user.displayName,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedCyberLabApp(
    currentUserId: String,
    displayName: String?,
    userEmail: String?
) {
    val labViewModel: CyberLabViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CyberLabViewModel(
                    repository = CyberRepository(db),
                    currentUserId = currentUserId,
                    displayName = displayName
                )
            }
        }
    )

    val mentorViewModel: MentorViewModel = viewModel(
        key = "mentor_$currentUserId",
        factory = viewModelFactory {
            initializer { MentorViewModel() }
        }
    )

    val profileState by labViewModel.profileState.collectAsStateWithLifecycle()
    val progressState by labViewModel.missionProgressState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isWorkspace = currentDestination?.route == CyberRoutes.WORKSPACE

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!isWorkspace) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    MAIN_TABS.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        val label = stringResource(tab.labelRes)
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = label
                                )
                            },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = CyberRoutes.MISSIONS
        ) {
            composable(CyberRoutes.MISSIONS) {
                MissionsDashboardScreen(
                    profileState = profileState,
                    progressState = progressState,
                    onOpenMission = { missionId ->
                        labViewModel.selectMission(missionId)
                        navController.navigate(CyberRoutes.WORKSPACE)
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            composable(CyberRoutes.LEARN) {
                LearnScreen(
                    profileState = profileState,
                    onCompleteModule = { modId, xp ->
                        labViewModel.completeLearnModule(modId, xp)
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            composable(CyberRoutes.MENTOR) {
                MentorScreen(
                    mentorViewModel = mentorViewModel,
                    modifier = Modifier.padding(innerPadding)
                )
            }
            composable(CyberRoutes.PROFILE) {
                ProfileScreen(
                    profileState = profileState,
                    userEmail = userEmail,
                    modifier = Modifier.padding(innerPadding)
                )
            }
            composable(CyberRoutes.WORKSPACE) {
                MissionWorkspaceScreen(
                    viewModel = labViewModel,
                    mentorViewModel = mentorViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
