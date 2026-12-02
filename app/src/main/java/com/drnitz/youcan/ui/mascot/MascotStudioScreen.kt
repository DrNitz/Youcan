package com.drnitz.youcan.ui.mascot

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drnitz.youcan.core.ai.MascotModelsDownloadState
import com.drnitz.youcan.core.designsystem.components.YoucanCard
import com.drnitz.youcan.core.designsystem.rememberBottomOverlayClearance
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.preferences.UserPreferences
import com.drnitz.youcan.domain.model.MascotContext
import com.drnitz.youcan.domain.model.MascotDialogueProvider
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.domain.model.MascotRelationship
import com.drnitz.youcan.domain.model.MascotTone

@Composable
fun MascotStudioScreen(
    viewModel: MascotViewModel,
    userPreferences: UserPreferences,
    onSetShowOnBlocker: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val mascots by viewModel.mascots.collectAsStateWithLifecycle()
    val activeMascot by viewModel.activeMascot.collectAsStateWithLifecycle()
    val modelState by viewModel.modelDownloadState.collectAsStateWithLifecycle()
    val haptic = rememberHapticFeedback()

    var showCreatorSheet by remember { mutableStateOf(false) }
    var editingMascot by remember { mutableStateOf<MascotItem?>(null) }

    val bottomClearance = rememberBottomOverlayClearance()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Active Mascot Showcase
        item {
            YoucanCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "YouCan Buddy",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val showcaseTapCountState = remember(activeMascot.id) { mutableIntStateOf(0) }
                    val showcaseTapCount = showcaseTapCountState.intValue
                    val showcaseReaction = remember(activeMascot, showcaseTapCount) {
                        if (showcaseTapCount > 0) {
                            MascotDialogueProvider.tapReactionFor(
                                mascot = activeMascot,
                                tapCount = showcaseTapCount,
                                subject = "topic",
                                blockedAppName = "App"
                            )
                        } else {
                            null
                        }
                    }

                    MascotSpeechCompanion(
                        mascot = activeMascot,
                        message = showcaseReaction?.bubbleLine ?: MascotDialogueProvider.messageFor(
                            mascot = activeMascot,
                            context = MascotContext.BLOCKER_SHIELD,
                            subject = "topic",
                            blockedAppName = "App"
                        ),
                        avatarSize = 144.dp,
                        maxBubbleWidth = 244.dp,
                        tapCount = showcaseTapCount,
                        tapReaction = showcaseReaction,
                        onMascotClick = {
                            haptic.lightClick()
                            showcaseTapCountState.intValue++
                        },
                        onBubbleClick = {
                            haptic.lightClick()
                            editingMascot = activeMascot
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Tap ${activeMascot.name} to preview or tap bubble to edit lines",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val customCount = activeMascot.resolvedCustomMessages.size
                    OutlinedButton(
                        onClick = {
                            haptic.lightClick()
                            editingMascot = activeMascot
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (customCount == 0) {
                                "Customize Pop-Up Bubble Messages"
                            } else {
                                "Edit Custom Messages ($customCount)"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            haptic.standardClick()
                            showCreatorSheet = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Create Mascot From Photo", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Saved Mascots List
        item {
            Text(
                text = "Your Characters (${mascots.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        items(mascots, key = { it.id }) { item ->
            val isSelected = item.id == activeMascot.id
            Surface(
                onClick = {
                    haptic.lightClick()
                    viewModel.selectMascot(item.id)
                },
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MascotAvatar(
                        mascot = item,
                        size = 64.dp,
                        animateBreathing = isSelected
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            if (item.isPrebuilt) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "Prebuilt",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${item.relationship.label} • ${item.tone.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(onClick = { editingMascot = item }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${item.name}")
                    }

                    if (!item.isPrebuilt) {
                        IconButton(onClick = { viewModel.deleteMascot(item.id) }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete ${item.name}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Visibility Toggle (Distraction Pop-Up Only)
        item {
            YoucanCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Distraction Pop-Up Display",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    MascotPlacementToggle(
                        title = "Show on Distraction Pop-Up",
                        subtitle = "Displays your active mascot whenever you open a distracting app",
                        checked = userPreferences.showMascotOnBlocker,
                        onCheckedChange = onSetShowOnBlocker
                    )
                }
            }
        }

        // ONNX Engine Management Card
        item {
            YoucanCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "On-Device ONNX AI Engine",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Runs U2-NetP background removal & White-Box Cartoonizer locally on your device for \$0.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    when (val st = modelState) {
                        is MascotModelsDownloadState.Ready -> {
                            val mb = viewModel.modelManager.totalDiskBytes() / (1024f * 1024f)
                            Text(
                                text = "Ready offline (${"%.1f".format(mb)} MB cached)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedButton(
                                onClick = { viewModel.deleteDownloadedModels() },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Clear Cached Models")
                            }
                        }
                        is MascotModelsDownloadState.Downloading -> {
                            LinearProgressIndicator(
                                progress = { st.progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Downloading ${st.currentModelName}... ${(st.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        is MascotModelsDownloadState.Error -> {
                            Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            Button(onClick = { viewModel.downloadCoreModels() }, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry Download (~10 MB)")
                            }
                        }
                        MascotModelsDownloadState.NotDownloaded -> {
                            Button(onClick = { viewModel.downloadCoreModels() }, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Download Offline ONNX Models (~10 MB)")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatorSheet) {
        MascotCreatorSheet(
            viewModel = viewModel,
            onDismiss = { showCreatorSheet = false },
            onMascotCreated = { showCreatorSheet = false }
        )
    }

    editingMascot?.let { target ->
        EditMascotDialog(
            mascot = target,
            onDismiss = { editingMascot = null },
            onSave = { name, rel, tone, messages ->
                viewModel.updateMascotMetadata(target.id, name, rel, tone, messages)
                editingMascot = null
            }
        )
    }
}

@Composable
private fun MascotPlacementToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun EditMascotDialog(
    mascot: MascotItem,
    onDismiss: () -> Unit,
    onSave: (String, MascotRelationship, MascotTone, List<String>) -> Unit
) {
    var name by remember(mascot.id) { mutableStateOf(mascot.name) }
    var relationship by remember(mascot.id) { mutableStateOf(mascot.relationship) }
    var tone by remember(mascot.id) { mutableStateOf(mascot.tone) }
    var customMessages by remember(mascot.id) { mutableStateOf(mascot.resolvedCustomMessages) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Edit ${mascot.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!mascot.isPrebuilt) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MascotRelationship.entries
                            .filter { it != MascotRelationship.PREBUILT }
                            .forEach { rel ->
                                FilterChip(
                                    selected = relationship == rel,
                                    onClick = { relationship = rel },
                                    label = { Text(rel.label) }
                                )
                            }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MascotTone.entries.forEach { t ->
                        FilterChip(
                            selected = tone == t,
                            onClick = { tone = t },
                            label = { Text(t.label) }
                        )
                    }
                }

                MascotBubbleMessageEditor(
                    mascotName = name,
                    relationship = relationship,
                    tone = tone,
                    customMessages = customMessages,
                    onCustomMessagesChanged = { customMessages = it }
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, relationship, tone, customMessages) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
