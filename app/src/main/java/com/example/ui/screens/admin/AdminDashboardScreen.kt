package com.example.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminRoute
import com.example.data.model.formatCurrency
import com.example.ui.components.BadgeTone
import com.example.ui.components.ErpCard
import com.example.ui.components.FeeDonutChart
import com.example.ui.components.KpiStatCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SimpleBarChart
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandSky
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.IceBlue
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.viewmodel.ErpUiData
import com.example.viewmodel.ErpViewModel
import java.util.Locale

@Composable
fun AdminDashboardScreen(uiState: ErpUiData, vm: ErpViewModel) {
    val stats = uiState.stats
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome Hero Card
        item {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    BrandSky
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge("Verified ${uiState.account?.userRole?.label ?: "Admin"}", BadgeTone.INFO)
                        Text(
                            text = "Welcome back, ${uiState.account?.displayName?.substringBefore(" ") ?: "Admin"}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Real-time overview of students, attendance, fees, and academics synced with Cloud Firestore.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // First-launch real Firestore sample data seeder (Admin only, when school is empty)
        if (uiState.students.isEmpty() && uiState.classes.isEmpty()) {
            item {
                ErpCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Initialize school",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Quick Start: Initialize Sample School Data",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "Your Firestore database is ready and empty. Populate real students, teachers, classes, fees, attendance, homework, exams, timetable, and notices in one tap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { vm.seedSampleData() },
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("seed_sample_data_button")
                        ) {
                            if (uiState.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("Seed Real Firestore Records")
                        }
                    }
                }
            }
        }

        // KPI Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiStatCard(
                        label = "Total Students",
                        value = stats.totalStudents.toString(),
                        subtitle = "${stats.activeStudents} active",
                        icon = Icons.Filled.Groups,
                        tint = BrandBlue,
                        containerTint = IceBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        label = "Total Teachers",
                        value = stats.totalTeachers.toString(),
                        subtitle = "Active faculty",
                        icon = Icons.Filled.Person,
                        tint = BrandIndigo,
                        containerTint = IndigoContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiStatCard(
                        label = "Classes",
                        value = stats.totalClasses.toString(),
                        subtitle = "Sections active",
                        icon = Icons.Filled.Class,
                        tint = BrandSky,
                        containerTint = SkyContainer,
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        label = "Today's Attendance",
                        value = String.format(Locale.US, "%.0f%%", stats.todayAttendancePercent),
                        subtitle = "${stats.todayPresent}P • ${stats.todayLate}L • ${stats.todayAbsent}A",
                        icon = Icons.AutoMirrored.Filled.FactCheck,
                        tint = SuccessGreen,
                        containerTint = SuccessContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Charts Row: Fee Collection Donut & Attendance Breakdown Bar Chart
        item {
            ErpCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SectionHeader(
                        title = "Fee Collection Statistics",
                        subtitle = "${stats.paidCount} paid • ${stats.partialCount} partial • ${stats.pendingCount} pending"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        FeeDonutChart(
                            collected = stats.totalFeesCollected,
                            pending = stats.totalFeesPending
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricLegendRow("Billed Total", formatCurrency(stats.totalFeesBilled), MaterialTheme.colorScheme.onSurface)
                            MetricLegendRow("Collected", formatCurrency(stats.totalFeesCollected), BrandBlue)
                            MetricLegendRow("Pending Dues", formatCurrency(stats.totalFeesPending), WarningAmber)
                        }
                    }
                }
            }
        }

        item {
            ErpCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(
                        title = "Today's Attendance Breakdown",
                        subtitle = "Live status counts recorded today"
                    )
                    SimpleBarChart(
                        bars = listOf(
                            Triple("Present", stats.todayPresent.toFloat(), SuccessGreen),
                            Triple("Late", stats.todayLate.toFloat(), WarningAmber),
                            Triple("Absent", stats.todayAbsent.toFloat(), ErrorRose)
                        )
                    )
                }
            }
        }

        // Quick Module Shortcuts
        item {
            SectionHeader(title = "Quick Actions", subtitle = "Jump straight into ERP workflows")
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Filled.Groups,
                    label = "Students",
                    tint = BrandBlue,
                    bg = IceBlue,
                    onClick = { vm.setAdminRoute(AdminRoute.STUDENTS) },
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.AutoMirrored.Filled.FactCheck,
                    label = "Attendance",
                    tint = SuccessGreen,
                    bg = SuccessContainer,
                    onClick = { vm.setAdminRoute(AdminRoute.ATTENDANCE) },
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Filled.AccountBalanceWallet,
                    label = "Fees",
                    tint = WarningAmber,
                    bg = WarningContainer,
                    onClick = { vm.setAdminRoute(AdminRoute.FEES) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    label = "Homework",
                    tint = BrandIndigo,
                    bg = IndigoContainer,
                    onClick = { vm.setAdminRoute(AdminRoute.HOMEWORK) },
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Filled.Quiz,
                    label = "Exams",
                    tint = BrandSky,
                    bg = SkyContainer,
                    onClick = { vm.setAdminRoute(AdminRoute.EXAMS) },
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Filled.Campaign,
                    label = "Notices",
                    tint = ErrorRose,
                    bg = ErrorContainer,
                    onClick = { vm.setAdminRoute(AdminRoute.ANNOUNCEMENTS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recent Activity Feed
        item {
            ErpCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "Recent Activities", subtitle = "Latest school events from Firestore")
                    if (uiState.recentActivities.isEmpty()) {
                        Text(
                            text = "No recent activity yet. Add classes, students, or announcements to see live updates.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.recentActivities.forEachIndexed { idx, act ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatusBadge(
                                    text = act.category,
                                    tone = when (act.category) {
                                        "FEE" -> BadgeTone.SUCCESS
                                        "NOTICE" -> BadgeTone.WARNING
                                        "EXAM" -> BadgeTone.ERROR
                                        else -> BadgeTone.INFO
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = act.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = act.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (idx < uiState.recentActivities.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun MetricLegendRow(label: String, value: String, color: Color) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ErpCard(modifier = modifier.clickable(onClick = onClick)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
