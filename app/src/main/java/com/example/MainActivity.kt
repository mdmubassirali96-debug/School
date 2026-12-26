package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.signOutFromFirebase
import com.example.data.model.AdminRoute
import com.example.data.model.PortalMode
import com.example.data.model.StudentRoute
import com.example.data.repository.AcademicRepository
import com.example.data.repository.ErpRepository
import com.example.ui.screens.admin.AdminDashboardScreen
import com.example.ui.screens.admin.AttendanceScreen
import com.example.ui.screens.admin.ClassesScreen
import com.example.ui.screens.admin.ExamsScreen
import com.example.ui.screens.admin.FeesScreen
import com.example.ui.screens.admin.HomeworkAdminScreen
import com.example.ui.screens.admin.ReportsScreen
import com.example.ui.screens.admin.SettingsScreen
import com.example.ui.screens.admin.StudentsScreen
import com.example.ui.screens.admin.TeachersScreen
import com.example.ui.screens.admin.TimetableAdminScreen
import com.example.ui.screens.admin.AnnouncementsAdminScreen
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.shell.PortalShell
import com.example.ui.screens.student.StudentPortalContent
import com.example.ui.theme.EduManageTheme
import com.example.viewmodel.ErpViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EduManageTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    EduManageAppRoot()
                }
            }
        }
    }
}

@Composable
fun EduManageAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        // Key composition AND ViewModel by uid so signing out/switching accounts resets all listeners cleanly
        key(user.uid) {
            AuthenticatedErpApp(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedErpApp(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: ErpViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                ErpViewModel(
                    erpRepo = ErpRepository(db),
                    academicRepo = AcademicRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val uiState by vm.state.collectAsStateWithLifecycle()

    // Auto-dismiss success banners after 4 seconds
    LaunchedEffect(uiState.banner?.timestampMs) {
        if (uiState.banner != null && uiState.banner?.isError == false) {
            delay(4000)
            vm.clearBanner()
        }
    }

    // BackHandler returns secondary tabs to their portal Dashboard
    BackHandler(
        enabled = (uiState.portalMode == PortalMode.ADMIN && uiState.adminRoute != AdminRoute.DASHBOARD) ||
            (uiState.portalMode == PortalMode.STUDENT && uiState.studentRoute != StudentRoute.DASHBOARD)
    ) {
        if (uiState.portalMode == PortalMode.ADMIN) {
            vm.setAdminRoute(AdminRoute.DASHBOARD)
        } else {
            vm.setStudentRoute(StudentRoute.DASHBOARD)
        }
    }

    if (uiState.isLoadingProfile) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Loading EduManage Pro…",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    PortalShell(
        uiState = uiState,
        onSelectPortalMode = vm::setPortalMode,
        onSelectAdminRoute = vm::setAdminRoute,
        onSelectStudentRoute = vm::setStudentRoute,
        onDismissBanner = vm::clearBanner,
        onSignOut = {
            signOutFromFirebase(credentialManager, scope)
        }
    ) {
        if (uiState.portalMode == PortalMode.ADMIN && uiState.isAdmin) {
            when (uiState.adminRoute) {
                AdminRoute.DASHBOARD -> AdminDashboardScreen(uiState, vm)
                AdminRoute.STUDENTS -> StudentsScreen(uiState, vm)
                AdminRoute.TEACHERS -> TeachersScreen(uiState, vm)
                AdminRoute.CLASSES -> ClassesScreen(uiState, vm)
                AdminRoute.ATTENDANCE -> AttendanceScreen(uiState, vm)
                AdminRoute.FEES -> FeesScreen(uiState, vm)
                AdminRoute.EXAMS -> ExamsScreen(uiState, vm)
                AdminRoute.HOMEWORK -> HomeworkAdminScreen(uiState, vm)
                AdminRoute.TIMETABLE -> TimetableAdminScreen(uiState, vm)
                AdminRoute.ANNOUNCEMENTS -> AnnouncementsAdminScreen(uiState, vm)
                AdminRoute.REPORTS -> ReportsScreen(uiState, vm)
                AdminRoute.SETTINGS -> SettingsScreen(uiState, vm, onSignOut = { signOutFromFirebase(credentialManager, scope) })
            }
        } else {
            StudentPortalContent(uiState = uiState, vm = vm)
        }
    }
}
