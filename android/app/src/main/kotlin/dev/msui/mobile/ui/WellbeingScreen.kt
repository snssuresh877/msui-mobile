package dev.msui.mobile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.msui.mobile.system.SystemActions
import dev.msui.mobile.ui.theme.LocalMsuiTokens
import dev.msui.mobile.wellbeing.WellbeingController

@Composable
fun WellbeingScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onBack: () -> Unit,
) {
    val tokens = LocalMsuiTokens.current
    val context = LocalContext.current
    val focus = state.persisted.config.focus

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "←",
                color = tokens.textSecondary,
                fontSize = 20.sp,
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(end = 14.dp, top = 4.dp, bottom = 4.dp),
            )
            Text(
                text = "Digital Wellbeing",
                color = tokens.textPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Light,
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Enable Wellbeing", color = tokens.textPrimary, fontSize = 16.sp)
                Text(
                    "Optional. On-demand only — zero background polling or uploads.",
                    color = tokens.textSecondary,
                    fontSize = 12.sp,
                )
            }
            Switch(
                checked = focus.enabled,
                onCheckedChange = { enabled ->
                    viewModel.updateConfig { it.copy(focus = it.focus.copy(enabled = enabled)) }
                    if (enabled) viewModel.refreshUsageStats()
                },
            )
        }

        if (!focus.enabled) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Wellbeing features are disabled. Turn them on above if you want screen-time awareness, daily goals, or focus sessions.",
                color = tokens.textSecondary,
                fontSize = 14.sp,
            )
            return@Column
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = tokens.divider)

        // Focus session controls
        Spacer(Modifier.height(16.dp))
        Text("FOCUS SESSION", color = tokens.accent, fontSize = 11.sp, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(8.dp))

        if (state.focusEvaluation.inFocus) {
            val minsLeft = (state.focusEvaluation.remainingSeconds / 60L).toInt()
            Text(
                text = "${state.focusEvaluation.reason} · ${WellbeingController.formatDurationMinutes(minsLeft)} left",
                color = tokens.textPrimary,
                fontSize = 18.sp,
            )
            Text(
                text = "End focus session",
                color = tokens.accent,
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable(role = Role.Button) { viewModel.stopFocusSession() }
                    .padding(vertical = 10.dp),
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf(15, 30, 60, 120).forEach { mins ->
                    Text(
                        text = "${mins}m",
                        color = tokens.textPrimary,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .clickable(role = Role.Button) {
                                viewModel.startFocusSession(mins, "${mins}m Focus")
                            }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Hide distracting apps during focus",
                color = tokens.textPrimary,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = focus.hideDistractingApps,
                onCheckedChange = { v ->
                    viewModel.updateConfig { it.copy(focus = it.focus.copy(hideDistractingApps = v)) }
                },
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "Daily goal: ${WellbeingController.formatDurationMinutes(focus.dailyGoalMinutes)}",
            color = tokens.textSecondary,
            fontSize = 13.sp,
        )
        Slider(
            value = focus.dailyGoalMinutes.toFloat(),
            onValueChange = { v ->
                viewModel.updateConfig { it.copy(focus = it.focus.copy(dailyGoalMinutes = v.toInt())) }
            },
            valueRange = 15f..480f,
        )

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = tokens.divider)
        Spacer(Modifier.height(16.dp))

        if (!state.hasUsageAccess) {
            Text("USAGE ACCESS REQUIRED", color = tokens.accent, fontSize = 11.sp, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "MSUI reads Android's UsageStatsManager only when you open this screen so it can display daily and weekly screen time locally. No data ever leaves your device.",
                color = tokens.textSecondary,
                fontSize = 14.sp,
            )
            Text(
                text = "Grant Usage Access",
                color = tokens.accent,
                fontSize = 15.sp,
                modifier = Modifier
                    .clickable(role = Role.Button) {
                        SystemActions.openUsageAccessSettings(context)
                    }
                    .padding(vertical = 12.dp),
            )
        } else {
            Text("TODAY", color = tokens.accent, fontSize = 11.sp, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = WellbeingController.formatDurationMinutes(state.dailyUsage.totalMinutes),
                color = tokens.textPrimary,
                fontSize = 36.sp,
                fontWeight = FontWeight.Light,
            )
            state.dailyUsage.goal?.let { goal ->
                Text(
                    text = if (goal.exceeded) {
                        "Goal exceeded (${goal.progressPercent}%)"
                    } else {
                        "${WellbeingController.formatDurationMinutes(goal.remainingMinutes)} remaining (${goal.progressPercent}%)"
                    },
                    color = if (goal.exceeded) tokens.accent else tokens.textSecondary,
                    fontSize = 13.sp,
                )
            }
            if (state.dailyUsage.reminderDue) {
                Text(
                    text = "Reminder: take a short break away from the screen.",
                    color = tokens.accent,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            Spacer(Modifier.height(14.dp))
            state.dailyUsage.topApps.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(row.label, color = tokens.textPrimary, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(
                        "${WellbeingController.formatDurationMinutes((row.totalForegroundMs / 60_000L).toInt())} · ${row.sharePercent}%",
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("PAST 7 DAYS", color = tokens.accent, fontSize = 11.sp, letterSpacing = 1.2.sp)
            Text(
                text = WellbeingController.formatDurationMinutes(state.weeklyUsage.totalMinutes),
                color = tokens.textPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = "Refresh stats",
                color = tokens.accent,
                fontSize = 13.sp,
                modifier = Modifier
                    .clickable(role = Role.Button) { viewModel.refreshUsageStats() }
                    .padding(vertical = 10.dp),
            )
        }

        Spacer(Modifier.height(18.dp))
        HorizontalDivider(color = tokens.divider)
        Spacer(Modifier.height(12.dp))
        Text("DISTRACTING APPS (FOCUS HIDE)", color = tokens.accent, fontSize = 11.sp, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(6.dp))
        state.allApps.sortedBy { it.label.lowercase() }.forEach { app ->
            val marked = app.packageName in focus.distractingPackages
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.toggleDistractingPackage(app.packageName) }
                    .padding(vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    app.label,
                    color = if (marked) tokens.accent else tokens.textPrimary,
                    fontSize = 14.sp,
                )
                Text(
                    if (marked) "hide in focus" else "",
                    color = tokens.textSecondary,
                    fontSize = 12.sp,
                )
            }
        }

        Spacer(Modifier.height(36.dp))
    }
}
