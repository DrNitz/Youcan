package com.drnitz.youcan.ui.timer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.util.rememberHapticFeedback

val DefaultStudySubjects = listOf(
    "General Study", "Math", "Computer Science", "Physics",
    "Languages", "Writing", "Medicine", "Engineering"
)

/**
 * Astryx by Meta-inspired Subject Selection Dialog.
 * Keeps the focus stage clean and distraction-free while offering fast subject selection.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AstryxSubjectDialog(
    currentSubject: String,
    onSubjectSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = rememberHapticFeedback()
    var customSubjectText by remember { mutableStateOf("") }
    val customSubjects = remember { mutableStateListOf<String>() }
    val allSubjects = DefaultStudySubjects + customSubjects

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Choose Subject",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Select a subject to track your study sessions and streaks:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    for (sub in allSubjects) {
                        val isSelected = sub.equals(currentSubject, ignoreCase = true)
                        Surface(
                            onClick = {
                                haptic.lightClick()
                                onSubjectSelected(sub)
                                onDismiss()
                            },
                            shape = CircleShape,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Custom subject input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customSubjectText,
                        onValueChange = { customSubjectText = it },
                        placeholder = { Text("Custom topic...", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val trimmed = customSubjectText.trim()
                            if (trimmed.isNotBlank()) {
                                if (!customSubjects.contains(trimmed) && !DefaultStudySubjects.contains(trimmed)) {
                                    customSubjects.add(trimmed)
                                }
                                haptic.success()
                                onSubjectSelected(trimmed)
                                onDismiss()
                            }
                        },
                        shape = CircleShape,
                        enabled = customSubjectText.isNotBlank()
                    ) {
                        Text("Add")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
fun SubjectTagPicker(
    currentSubject: String,
    onSubjectSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    var showCustomSubjectDialog by remember { mutableStateOf(false) }
    var customSubjectText by remember { mutableStateOf("") }
    val customSubjects = remember { mutableStateListOf<String>() }

    if (showCustomSubjectDialog) {
        AlertDialog(
            onDismissRequest = { showCustomSubjectDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Add Custom Subject", style = MaterialTheme.typography.titleMedium) },
            text = {
                OutlinedTextField(
                    value = customSubjectText,
                    onValueChange = { customSubjectText = it },
                    placeholder = { Text("e.g. Organic Chemistry, Algorithms...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = customSubjectText.trim()
                        if (trimmed.isNotBlank()) {
                            if (!customSubjects.contains(trimmed) && !DefaultStudySubjects.contains(trimmed)) {
                                customSubjects.add(trimmed)
                            }
                            haptic.success()
                            onSubjectSelected(trimmed)
                            customSubjectText = ""
                            showCustomSubjectDialog = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomSubjectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val allSubjects = DefaultStudySubjects + customSubjects

    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (sub in allSubjects) {
            val isSelected = sub.equals(currentSubject, ignoreCase = true)
            FilterChip(
                selected = isSelected,
                onClick = {
                    haptic.lightClick()
                    onSubjectSelected(sub)
                },
                label = { Text(sub) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                    labelColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }

        FilterChip(
            selected = false,
            onClick = {
                haptic.lightClick()
                showCustomSubjectDialog = true
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = { Text("Custom") },
            shape = CircleShape,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                labelColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}
