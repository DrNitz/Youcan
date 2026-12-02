package com.drnitz.youcan.ui.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.core.designsystem.components.SegmentedPill
import com.drnitz.youcan.core.util.rememberHapticFeedback
import com.drnitz.youcan.data.local.entity.FavoriteQuoteEntity
import com.drnitz.youcan.data.local.entity.UserMantraEntity
import com.drnitz.youcan.widget.QuoteSourceMode
import com.drnitz.youcan.widget.WidgetHelpers

enum class QuotesLibraryTab(val label: String) {
    FAVORITES("Favorites"),
    CUSTOM("My Quotes")
}

/**
 * Bottom sheet component to browse favorited quotes and add/manage multiple custom quotes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuotesLibrarySheet(
    favoriteQuotes: List<FavoriteQuoteEntity>,
    userMantras: List<UserMantraEntity>,
    sourceMode: QuoteSourceMode,
    currentQuoteText: String?,
    initialTab: QuotesLibraryTab = QuotesLibraryTab.FAVORITES,
    onDismiss: () -> Unit,
    onSelectSourceMode: (QuoteSourceMode) -> Unit,
    onShowFavoriteQuote: (FavoriteQuoteEntity) -> Unit,
    onRemoveFavoriteQuote: (FavoriteQuoteEntity) -> Unit,
    onAddCustomQuotes: (List<String>) -> Unit,
    onShowCustomMantra: (UserMantraEntity) -> Unit,
    onToggleCustomMantra: (UserMantraEntity) -> Unit,
    onDeleteCustomMantra: (UserMantraEntity) -> Unit
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }
    var draftQuotesText by rememberSaveable { mutableStateOf("") }
    var sessionAddedCount by rememberSaveable { mutableIntStateOf(0) }
    val parsedDraftQuotes = remember(draftQuotesText) {
        WidgetHelpers.parseBulkCustomQuotes(draftQuotesText)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Quotes Library",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "View favorites or add multiple personal quotes",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        haptic.lightClick()
                        onDismiss()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close quotes library",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            SegmentedPill(
                items = QuotesLibraryTab.entries,
                selectedIndex = QuotesLibraryTab.entries.indexOf(selectedTab),
                onSelect = { index -> selectedTab = QuotesLibraryTab.entries[index] },
                label = { tab ->
                    when (tab) {
                        QuotesLibraryTab.FAVORITES -> "Favorites (${favoriteQuotes.size})"
                        QuotesLibraryTab.CUSTOM -> "My Quotes (${userMantras.size})"
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Rotation source filter synced between Home card and Widget
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rotate:",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(QuoteSourceMode.entries) { mode ->
                        val isSelected = sourceMode == mode
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                haptic.lightClick()
                                onSelectSourceMode(mode)
                            },
                            label = {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.heightIn(min = 44.dp)
                        )
                    }
                }
            }

            val activeCustomCount = remember(userMantras) { userMantras.count { it.isActive } }
            val fallbackHint = when {
                sourceMode == QuoteSourceMode.FAVORITES_ONLY && favoriteQuotes.isEmpty() ->
                    "No favorites saved yet - showing default category quotes until you favorite one."
                sourceMode == QuoteSourceMode.CUSTOM_ONLY && activeCustomCount == 0 ->
                    "No active custom quotes yet - add or enable one below to show only your quotes."
                else -> null
            }
            if (fallbackHint != null) {
                Text(
                    text = fallbackHint,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    QuotesLibraryTab.FAVORITES -> {
                        if (favoriteQuotes.isEmpty()) {
                            item(key = "favorites_empty") {
                                EmptyQuotesStateCard(
                                    icon = Icons.Rounded.FavoriteBorder,
                                    title = "No favorite quotes yet",
                                    message = "Tap the heart button on your Home quote card whenever a line resonates. Saved favorites appear right here."
                                )
                            }
                        } else {
                            items(
                                items = favoriteQuotes,
                                key = { "fav_${it.id}_${it.quoteText.hashCode()}" }
                            ) { favorite ->
                                val isCurrentlyShown = currentQuoteText == favorite.quoteText
                                FavoriteQuoteRowCard(
                                    favorite = favorite,
                                    isCurrentlyShown = isCurrentlyShown,
                                    onShow = {
                                        haptic.lightClick()
                                        onShowFavoriteQuote(favorite)
                                        onDismiss()
                                    },
                                    onCopy = {
                                        haptic.lightClick()
                                        copyQuoteToClipboard(context, favorite.quoteText, favorite.author)
                                    },
                                    onRemove = {
                                        haptic.toggleCheck()
                                        onRemoveFavoriteQuote(favorite)
                                    }
                                )
                            }
                        }
                    }

                    QuotesLibraryTab.CUSTOM -> {
                        item(key = "custom_composer") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Add Personal Quotes",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "1 per line for batch add",
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    OutlinedTextField(
                                        value = draftQuotesText,
                                        onValueChange = { draftQuotesText = it },
                                        placeholder = {
                                            Text(
                                                text = "Write a quote, mantra, or reminder...\nPut multiple quotes on separate lines to add all at once.",
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp)
                                            )
                                        },
                                        minLines = 2,
                                        maxLines = 5,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    AnimatedVisibility(visible = sessionAddedCount > 0) {
                                        Text(
                                            text = "Saved $sessionAddedCount custom quote${if (sessionAddedCount == 1) "" else "s"} - add another anytime.",
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (draftQuotesText.isNotEmpty()) {
                                            TextButton(
                                                onClick = {
                                                    haptic.lightClick()
                                                    draftQuotesText = ""
                                                },
                                                modifier = Modifier.heightIn(min = 44.dp)
                                            ) {
                                                Text("Clear")
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }

                                        Button(
                                            onClick = {
                                                if (parsedDraftQuotes.isNotEmpty()) {
                                                    haptic.toggleCheck()
                                                    onAddCustomQuotes(parsedDraftQuotes)
                                                    sessionAddedCount += parsedDraftQuotes.size
                                                    draftQuotesText = ""
                                                }
                                            },
                                            enabled = parsedDraftQuotes.isNotEmpty(),
                                            modifier = Modifier.heightIn(min = 44.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (parsedDraftQuotes.size > 1) {
                                                    Icons.AutoMirrored.Rounded.PlaylistAdd
                                                } else {
                                                    Icons.Rounded.Add
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = when {
                                                    parsedDraftQuotes.size > 1 -> "Add ${parsedDraftQuotes.size} Quotes"
                                                    else -> "Add Quote"
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (userMantras.isEmpty()) {
                            item(key = "custom_empty") {
                                EmptyQuotesStateCard(
                                    icon = Icons.Rounded.FormatQuote,
                                    title = "No custom quotes added yet",
                                    message = "Add your own study lines, book excerpts, or reminders above. Active quotes rotate on Home and on the Home Screen Quote Widget."
                                )
                            }
                        } else {
                            items(
                                items = userMantras,
                                key = { "mantra_${it.id}_${it.createdAt}" }
                            ) { mantra ->
                                CustomMantraRowCard(
                                    mantra = mantra,
                                    isCurrentlyShown = currentQuoteText == mantra.text,
                                    onShow = {
                                        haptic.lightClick()
                                        onShowCustomMantra(mantra)
                                        onDismiss()
                                    },
                                    onToggleActive = {
                                        haptic.toggleCheck()
                                        onToggleCustomMantra(mantra)
                                    },
                                    onCopy = {
                                        haptic.lightClick()
                                        copyQuoteToClipboard(context, mantra.text, "Personal Mantra")
                                    },
                                    onDelete = {
                                        haptic.toggleCheck()
                                        onDeleteCustomMantra(mantra)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteQuoteRowCard(
    favorite: FavoriteQuoteEntity,
    isCurrentlyShown: Boolean,
    onShow: () -> Unit,
    onCopy: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (isCurrentlyShown) 1.5.dp else 1.dp,
            color = if (isCurrentlyShown) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "“${favorite.quoteText}”",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "- ${favorite.author}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isCurrentlyShown) {
                        Text(
                            text = "Showing now",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onShow,
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(text = "Show")
                    }

                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy quote",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Remove from favorites",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomMantraRowCard(
    mantra: UserMantraEntity,
    isCurrentlyShown: Boolean,
    onShow: () -> Unit,
    onToggleActive: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = if (isCurrentlyShown) 1.5.dp else 1.dp,
            color = if (isCurrentlyShown) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier.alpha(if (mantra.isActive) 1f else 0.65f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "“${mantra.text}”",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isCurrentlyShown -> "Showing now"
                        mantra.isActive -> "In rotation"
                        else -> "Paused"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = if (mantra.isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onShow,
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(text = "Show")
                    }

                    Switch(
                        checked = mantra.isActive,
                        onCheckedChange = { onToggleActive() }
                    )

                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy custom quote",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete custom quote",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyQuotesStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun copyQuoteToClipboard(context: Context, quoteText: String, author: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Quote", "\"$quoteText\" - $author"))
    Toast.makeText(context, "Quote copied", Toast.LENGTH_SHORT).show()
}
