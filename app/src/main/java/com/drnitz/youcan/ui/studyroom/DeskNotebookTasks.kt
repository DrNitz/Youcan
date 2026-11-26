package com.drnitz.youcan.ui.studyroom

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drnitz.youcan.domain.model.TaskItem

/**
 * Open spiral study notebook resting on the right side of the desk.
 * Previews today's checklist with checkboxes. Tapping opens the full task sheet.
 */
@Composable
fun DeskNotebookTasks(
    tasks: List<TaskItem>,
    onToggleTask: (TaskItem) -> Unit,
    onOpenTasksSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    InteractiveHotspot(
        onClick = onOpenTasksSheet,
        badgeLabel = "${tasks.count { it.isCompleted }}/${tasks.size}",
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Open Notebook Page
            Surface(
                modifier = Modifier
                    .width(138.dp)
                    .height(98.dp)
                    .rotate(2.0f)
                    .shadow(8.dp, RoundedCornerShape(topStart = 4.dp, topEnd = 8.dp, bottomEnd = 8.dp, bottomStart = 4.dp), ambientColor = Color.Black.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 8.dp, bottomEnd = 8.dp, bottomStart = 4.dp),
                color = Color(0xFFF9F6EE), // Warm ivory parchment
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2D9C8))
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Spiral binding rings edge
                    Column(
                        modifier = Modifier
                            .width(12.dp)
                            .fillMaxSize()
                            .background(Color(0xFFEADBCE))
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        repeat(5) {
                            Box(
                                modifier = Modifier
                                    .size(width = 6.dp, height = 3.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF8C7E72))
                            )
                        }
                    }

                    // Ruled notebook content
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        // Notebook Title
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Today's Study Log",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF5A4A42),
                                fontFamily = FontFamily.Serif
                            )
                        }

                        // Preview first 2-3 tasks
                        if (tasks.isEmpty()) {
                            Text(
                                text = "No tasks yet. Tap to add your goals for today!",
                                fontSize = 7.5.sp,
                                color = Color(0xFF9E8E84),
                                lineHeight = 10.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        } else {
                            tasks.take(3).forEach { task ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleTask(task) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .border(0.8.dp, if (task.isCompleted) Color(0xFF38A169) else Color(0xFF9E8E84), RoundedCornerShape(2.dp))
                                            .background(if (task.isCompleted) Color(0xFFC6F6D5) else Color.Transparent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (task.isCompleted) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Color(0xFF22543D),
                                                modifier = Modifier.size(7.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(4.dp))

                                    Text(
                                        text = task.task,
                                        fontSize = 8.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (task.isCompleted) Color(0xFFA0AEC0) else Color(0xFF2D3748),
                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(3.dp))

            // Stylized Study Pencil resting alongside
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(60.dp)
                    .rotate(8.0f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFFE28743), // Amber yellow pencil body
                                Color(0xFFE28743),
                                Color(0xFFEEDBBD), // Sharpened wood tip
                                Color(0xFF2D3748)  // Graphite lead
                            )
                        )
                    )
            )
        }
    }
}
