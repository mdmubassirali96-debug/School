package com.example.ui.screens.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminRoute
import com.example.data.model.PortalMode
import com.example.data.model.StudentRoute
import com.example.ui.components.AvatarBadge
import com.example.ui.components.BadgeTone
import com.example.ui.components.StatusBadge
import com.example.ui.components.ToastBanner
import com.example.viewmodel.ErpUiData
import kotlinx.coroutines.launch

fun adminIcon(route: AdminRoute): ImageVector = when (route) {
    AdminRoute.DASHBOARD -> Icons.Filled.Dashboard
    AdminRoute.STUDENTS -> Icons.Filled.Groups
    AdminRoute.TEACHERS -> Icons.Filled.Person
    AdminRoute.CLASSES -> Icons.Filled.Class
    AdminRoute.ATTENDANCE -> Icons.AutoMirrored.Filled.FactCheck
    AdminRoute.FEES -> Icons.Filled.AccountBalanceWallet
    AdminRoute.EXAMS -> Icons.Filled.Quiz
    AdminRoute.HOMEWORK -> Icons.AutoMirrored.Filled.Assignment
    AdminRoute.TIMETABLE -> Icons.Filled.Schedule
    AdminRoute.ANNOUNCEMENTS -> Icons.Filled.Campaign
    AdminRoute.REPORTS -> Icons.Filled.Assessment
    AdminRoute.SETTINGS -> Icons.Filled.Settings
}

fun studentIcon(route: StudentRoute): ImageVector = when (route) {
    StudentRoute.DASHBOARD -> Icons.Filled.Dashboard
    StudentRoute.PROFILE -> Icons.Filled.Person
    StudentRoute.ATTENDANCE -> Icons.AutoMirrored.Filled.FactCheck
    StudentRoute.FEES -> Icons.Filled.AccountBalanceWallet
    StudentRoute.HOMEWORK -> Icons.AutoMirrored.Filled.Assignment
    StudentRoute.RESULTS -> Icons.Filled.Quiz
    StudentRoute.TIMETABLE -> Icons.Filled.Schedule
    StudentRoute.ANNOUNCEMENTS -> Icons.Filled.Campaign
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalShell(
    uiState: ErpUiData,
    onSelectPortalMode: (PortalMode) -> Unit,
    onSelectAdminRoute: (AdminRoute) -> Unit,
    onSelectStudentRoute: (StudentRoute) -> Unit,
    onDismissBanner: () -> Unit,
    onSignOut: () -> Unit,
    content: @Composable () -> Unit
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val currentTitle = if (uiState.portalMode == PortalMode.ADMIN) {
        uiState.adminRoute.label
    } else {
        uiState.studentRoute.label
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        val sidebarContent: @Composable (closeDrawer: () -> Unit) -> Unit = { closeDrawer ->
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(268.dp)
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                // Brand logo
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.School,
                            contentDescription = "EduManage Pro",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EduManage Pro",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = uiState.portalMode.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }

                // Role switcher ONLY visible to authorized Admin users
                if (uiState.isAdmin) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        TextButton(
                            onClick = {
                                val next = if (uiState.portalMode == PortalMode.ADMIN) PortalMode.STUDENT else PortalMode.ADMIN
                                onSelectPortalMode(next)
                                closeDrawer()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("portal_mode_switch")
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = "Switch portal", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (uiState.portalMode == PortalMode.ADMIN) "Preview Student View" else "Back to Admin Portal",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(6.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (uiState.portalMode == PortalMode.ADMIN) {
                        AdminRoute.entries.forEach { route ->
                            NavigationDrawerItem(
                                label = { Text(route.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(adminIcon(route), contentDescription = route.label) },
                                selected = uiState.adminRoute == route,
                                onClick = {
                                    onSelectAdminRoute(route)
                                    closeDrawer()
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("nav_admin_${route.name.lowercase()}")
                            )
                        }
                    } else {
                        StudentRoute.entries.forEach { route ->
                            NavigationDrawerItem(
                                label = { Text(route.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(studentIcon(route), contentDescription = route.label) },
                                selected = uiState.studentRoute == route,
                                onClick = {
                                    onSelectStudentRoute(route)
                                    closeDrawer()
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("nav_student_${route.name.lowercase()}")
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))

                // Account footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AvatarBadge(name = uiState.account?.displayName ?: "User", sizeDp = 38)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.account?.displayName ?: "Account",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiState.account?.userRole?.label ?: "Student",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = currentTitle,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (uiState.isAdmin && uiState.portalMode == PortalMode.STUDENT) {
                                    StatusBadge("Preview", BadgeTone.WARNING)
                                }
                            }
                        },
                        navigationIcon = {
                            if (!isExpanded) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_menu_button")
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu")
                                }
                            }
                        },
                        actions = {
                            if (uiState.isAdmin) {
                                IconButton(
                                    onClick = {
                                        val next = if (uiState.portalMode == PortalMode.ADMIN) PortalMode.STUDENT else PortalMode.ADMIN
                                        onSelectPortalMode(next)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapHoriz,
                                        contentDescription = "Switch portal mode",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(onClick = onSignOut) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign out",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                },
                bottomBar = {
                    if (!isExpanded) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            if (uiState.portalMode == PortalMode.ADMIN) {
                                val quick = listOf(
                                    AdminRoute.DASHBOARD,
                                    AdminRoute.STUDENTS,
                                    AdminRoute.ATTENDANCE,
                                    AdminRoute.FEES,
                                    AdminRoute.EXAMS
                                )
                                quick.forEach { route ->
                                    NavigationBarItem(
                                        selected = uiState.adminRoute == route,
                                        onClick = { onSelectAdminRoute(route) },
                                        icon = { Icon(adminIcon(route), contentDescription = route.label) },
                                        label = { Text(route.shortLabel, maxLines = 1) }
                                    )
                                }
                            } else {
                                val quick = listOf(
                                    StudentRoute.DASHBOARD,
                                    StudentRoute.ATTENDANCE,
                                    StudentRoute.FEES,
                                    StudentRoute.HOMEWORK,
                                    StudentRoute.RESULTS
                                )
                                quick.forEach { route ->
                                    NavigationBarItem(
                                        selected = uiState.studentRoute == route,
                                        onClick = { onSelectStudentRoute(route) },
                                        icon = { Icon(studentIcon(route), contentDescription = route.label) },
                                        label = { Text(route.shortLabel, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    ToastBanner(banner = uiState.banner, onDismiss = onDismissBanner)
                    if (!uiState.streamError.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = uiState.streamError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        content()
                    }
                }
            }
        }

        if (isExpanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                Surface(shadowElevation = 1.dp) {
                    sidebarContent {}
                }
                Box(modifier = Modifier.weight(1f)) {
                    mainScaffold()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.width(276.dp)
                    ) {
                        sidebarContent { scope.launch { drawerState.close() } }
                    }
                }
            ) {
                mainScaffold()
            }
        }
    }
}
