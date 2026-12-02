package com.drnitz.youcan.ui.mascot

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drnitz.youcan.domain.model.MascotContext
import com.drnitz.youcan.domain.model.MascotDialogueProvider
import com.drnitz.youcan.domain.model.MascotItem
import com.drnitz.youcan.domain.model.MascotRelationship
import com.drnitz.youcan.domain.model.MascotTone

private const val MAX_CUSTOM_BUBBLE_MESSAGES = 15

/**
 * Shared bubble-message configurator used by both MascotCreatorSheet and EditMascotDialog.
 * Users can pick Auto Lines or build a list of multiple custom distraction pop-up lines.
 */
@Composable
fun MascotBubbleMessageEditor(
    mascotName: String,
    relationship: MascotRelationship,
    tone: MascotTone,
    customMessages: List<String>,
    onCustomMessagesChanged: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val nonBlankSaved = remember(customMessages) {
        customMessages.map { it.trim() }.filter { it.isNotEmpty() }
    }
    var useCustomMode by remember { mutableStateOf(nonBlankSaved.isNotEmpty()) }
    var draftSlots by remember {
        mutableStateOf(
            if (nonBlankSaved.isNotEmpty()) nonBlankSaved else listOf("")
        )
    }
    var sampleSeed by remember { mutableIntStateOf(0) }

    val presets = remember(relationship, tone) {
        MascotDialogueProvider.blockerPresetTemplates(relationship, tone)
    }

    val activeCustomForPreview = remember(useCustomMode, customMessages) {
        if (useCustomMode) customMessages.map { it.trim() }.filter { it.isNotEmpty() } else emptyList()
    }

    val previewMascot = remember(mascotName, relationship, tone, activeCustomForPreview) {
        MascotItem(
            id = 0L,
            name = mascotName.trim().ifEmpty { relationship.defaultName },
            relationship = relationship,
            tone = tone,
            customMessages = activeCustomForPreview
        )
    }

    val previewMessage = MascotDialogueProvider.messageFor(
        mascot = previewMascot,
        context = MascotContext.BLOCKER_SHIELD,
        subject = "topic",
        blockedAppName = "App",
        variationSeed = sampleSeed
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Pop-Up Bubble Lines",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !useCustomMode,
                onClick = {
                    val savedSlots = draftSlots.map { it.trim() }.filter { it.isNotEmpty() }
                    if (savedSlots.isNotEmpty()) {
                        draftSlots = savedSlots
                    }
                    useCustomMode = false
                    onCustomMessagesChanged(emptyList())
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Auto Lines") }
            )
            FilterChip(
                selected = useCustomMode,
                onClick = {
                    useCustomMode = true
                    val nonEmpty = draftSlots.map { it.trim() }.filter { it.isNotEmpty() }
                    if (nonEmpty.isEmpty()) {
                        val firstPreset = presets.firstOrNull().orEmpty()
                        draftSlots = listOf(firstPreset)
                        onCustomMessagesChanged(if (firstPreset.isNotBlank()) listOf(firstPreset) else emptyList())
                    } else {
                        draftSlots = nonEmpty
                        onCustomMessagesChanged(nonEmpty)
                    }
                },
                leadingIcon = {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = {
                    val count = draftSlots.count { it.isNotBlank() }
                    Text(if (useCustomMode && count > 0) "My Messages ($count)" else "My Messages")
                }
            )
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            MascotSpeechBubble(
                speakerName = previewMascot.name,
                speakerRole = relationship.label,
                message = previewMessage,
                isCustomMessage = activeCustomForPreview.isNotEmpty(),
                tailPlacement = MascotBubbleTailPlacement.NONE,
                maxBubbleWidth = 264.dp
            )
        }

        val previewCount = if (useCustomMode) activeCustomForPreview.size else 4
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (!useCustomMode) {
                    "Rotates short lines for ${relationship.label}."
                } else if (activeCustomForPreview.isEmpty()) {
                    "Add lines below, or tap a starter chip."
                } else {
                    "Rotates your ${activeCustomForPreview.size} custom ${if (activeCustomForPreview.size == 1) "line" else "lines"}."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (previewCount > 1) {
                TextButton(
                    onClick = { sampleSeed++ },
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Next Line")
                }
            }
        }

        if (useCustomMode) {
            Text(
                text = "Tap a starter to add it:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.forEach { preset ->
                    SuggestionChip(
                        onClick = {
                            val updated = draftSlots.toMutableList()
                            val blankIdx = updated.indexOfFirst { it.isBlank() }
                            if (blankIdx >= 0) {
                                updated[blankIdx] = preset
                            } else if (updated.size < MAX_CUSTOM_BUBBLE_MESSAGES && !updated.contains(preset)) {
                                updated.add(preset)
                            }
                            draftSlots = updated
                            onCustomMessagesChanged(updated)
                            sampleSeed = (updated.indexOf(preset)).coerceAtLeast(0)
                        },
                        shape = RoundedCornerShape(14.dp),
                        label = {
                            Text(
                                text = preset
                                    .replace("{app}", "App", ignoreCase = true)
                                    .replace("{topic}", "topic", ignoreCase = true),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                draftSlots.forEachIndexed { index, value ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { nextText ->
                                val updated = draftSlots.toMutableList()
                                updated[index] = nextText
                                draftSlots = updated
                                onCustomMessagesChanged(updated)
                            },
                            label = { Text("Line ${index + 1}") },
                            placeholder = { Text("e.g. Close {app}. Back to {topic}.") },
                            maxLines = 2,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val updated = draftSlots.toMutableList()
                                if (updated.size <= 1) {
                                    updated[0] = ""
                                } else {
                                    updated.removeAt(index)
                                }
                                draftSlots = updated
                                onCustomMessagesChanged(updated)
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (draftSlots.size <= 1) "Clear line" else "Remove line ${index + 1}"
                            )
                        }
                    }
                }
            }

            if (draftSlots.size < MAX_CUSTOM_BUBBLE_MESSAGES) {
                OutlinedButton(
                    onClick = {
                        val updated = draftSlots + ""
                        draftSlots = updated
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Another Message")
                }
            }

            Text(
                text = "Optional tags: {app} inserts the blocked app name, {topic} inserts your session name.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
