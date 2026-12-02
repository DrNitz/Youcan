package com.drnitz.youcan.ui.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.designsystem.rememberCurrentMinuteDateTime
import com.drnitz.youcan.core.designsystem.rememberFabBottomMargin
import com.drnitz.youcan.core.util.PermissionHelper
import com.drnitz.youcan.core.util.WidgetPinningHelper
import com.drnitz.youcan.domain.model.StudyReminderItem
import com.drnitz.youcan.widget.RemindersWidgetReceiver
import java.time.LocalDate
import java.time.LocalDateTime

@Composable
fun RemindersScreen(
    reminders: List<StudyReminderItem>,
    onToggleReminder: (StudyReminderItem, Boolean) -> Unit,
    onDeleteReminder: (StudyReminderItem) -> Unit,
    onAddReminder: (title: String, hour: Int, minute: Int, daysOfWeek: List<Int>, oneOffDate: LocalDate?) -> Unit,
    onToggleReminderCompleted: ((StudyReminderItem) -> Unit)? = null,
    onRescheduleReminder: ((StudyReminderItem, String, Int, Int, List<Int>, LocalDate?) -> Unit)? = null,
    now: LocalDateTime = rememberCurrentMinuteDateTime(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<StudyReminderItem?>(null) }
    val canScheduleExact = remember { PermissionHelper.canScheduleExactAlarms(context) }

    val listBottomPadding = rememberBottomOverlayClearance(hasFab = true, basePadding = 16.dp)
    val fabBottomMargin = rememberFabBottomMargin()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = listBottomPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!canScheduleExact) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Exact Alarm Permission Required",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "To deliver reminders on time, please allow exact alarms in system settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(onClick = { PermissionHelper.openExactAlarmSettings(context) }) {
                                Text("Open Settings")
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Study Reminders",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Survives reboot and battery optimization",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = {
                            WidgetPinningHelper.pinWidget(context, RemindersWidgetReceiver::class.java, "Study Reminders Widget")
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = "Pin Widget",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (reminders.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        Text(
                            text = "No study reminders scheduled",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(reminders, key = { it.id }) { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        onToggle = { isEnabled -> onToggleReminder(reminder, isEnabled) },
                        onDelete = { onDeleteReminder(reminder) },
                        onToggleCompleted = onToggleReminderCompleted?.let { cb -> { cb(reminder) } },
                        onEdit = onRescheduleReminder?.let { { editingReminder = reminder } },
                        now = now
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(bottom = fabBottomMargin, end = 16.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add Reminder"
            )
        }
    }

    if (showAddDialog) {
        AddReminderDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, hour, min, days, oneOffDate ->
                onAddReminder(title, hour, min, days, oneOffDate)
                showAddDialog = false
            }
        )
    }

    editingReminder?.let { target ->
        AddReminderDialog(
            initialReminder = target,
            onDismiss = { editingReminder = null },
            onSave = { title, hour, min, days, oneOffDate ->
                onRescheduleReminder?.invoke(target, title, hour, min, days, oneOffDate)
                editingReminder = null
            }
        )
    }
}
