package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.AppStrings
import com.example.data.ChatTurn
import com.example.ui.AiChatStatus
import com.example.ui.theme.Obsidian
import com.example.ui.theme.StatusAvailable

@Composable
fun AiAssistantScreen(
    history: List<ChatTurn>,
    aiStatus: AiChatStatus,
    deepThinkingEnabled: Boolean,
    activeLotsCount: Int,
    language: AppLanguage,
    strings: AppStrings,
    onToggleDeepThinking: (Boolean) -> Unit,
    onSendPrompt: (String) -> Unit,
    onDismissError: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = remember(language) {
        if (language == AppLanguage.HI) {
            listOf(
                "मेरे आस-पास सबसे सस्ती पार्किंग कौन सी है?",
                "EV चार्जिंग वाली कवर्ड पार्किंग सुझाएं",
                "SUV के लिए 4 घंटे का GST सहित खर्च बताएं",
                "CSMT फुल है, कोई नज़दीकी विकल्प दें"
            )
        } else {
            listOf(
                "Cheapest parking near me right now?",
                "Best covered EV parking with sensor data",
                "Estimate 4hr SUV cost with GST in Mumbai",
                "CSMT parking is full — suggest alternatives"
            )
        }
    }

    LaunchedEffect(history.size, aiStatus) {
        if (history.isNotEmpty()) {
            listState.animateScrollToItem(history.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(bottom = 80.dp)
    ) {
        // Header with High Thinking Toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Obsidian)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StatusAvailable.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = StatusAvailable,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(strings.aiTitle, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            "$activeLotsCount live hubs indexed · ${if (deepThinkingEnabled) "High Thinking" else "Quick Mode"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusAvailable
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF17202B))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Psychology, contentDescription = null, tint = StatusAvailable, modifier = Modifier.size(18.dp))
                    Column {
                        Text("Deep Thinking Mode", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        Text("Multi-step cost, EV & route reasoning", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    }
                }
                Switch(
                    checked = deepThinkingEnabled,
                    onCheckedChange = onToggleDeepThinking,
                    colors = SwitchDefaults.colors(checkedThumbColor = Obsidian, checkedTrackColor = StatusAvailable),
                    modifier = Modifier.testTag("ai_deep_thinking_switch")
                )
            }
        }

        // Quick prompt suggestions
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickPrompts) { prompt ->
                Surface(
                    onClick = { onSendPrompt(prompt) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        prompt,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Conversation feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(history, key = { it.id }) { turn ->
                ChatBubble(turn = turn)
            }

            when (aiStatus) {
                is AiChatStatus.Thinking -> {
                    item {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = StatusAvailable,
                                strokeWidth = 2.dp
                            )
                            Text(
                                if (deepThinkingEnabled) "Analyzing live rates, slots & EV hubs..." else "Thinking...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is AiChatStatus.Streaming -> {
                    item {
                        ChatBubble(
                            turn = ChatTurn(
                                id = "streaming",
                                fromUser = false,
                                text = aiStatus.partialText,
                                usedHighThinking = deepThinkingEnabled
                            )
                        )
                    }
                }
                is AiChatStatus.Error -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                aiStatus.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDismissError) { Text("Dismiss") }
                        }
                    }
                }
                AiChatStatus.Idle -> Unit
            }
        }

        // Input Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text(strings.aiPlaceholder, style = MaterialTheme.typography.bodySmall) },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = StatusAvailable,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_prompt_input")
            )
            IconButton(
                onClick = {
                    val toSend = draft
                    draft = ""
                    onSendPrompt(toSend)
                },
                enabled = draft.isNotBlank() && aiStatus !is AiChatStatus.Thinking && aiStatus !is AiChatStatus.Streaming,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (draft.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .testTag("ai_send_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send prompt",
                    tint = if (draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatBubble(turn: ChatTurn) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (turn.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (turn.fromUser) 18.dp else 4.dp,
                        bottomEnd = if (turn.fromUser) 4.dp else 18.dp
                    )
                )
                .background(
                    if (turn.fromUser) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surface
                )
                .border(
                    width = if (turn.fromUser) 0.dp else 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (turn.fromUser) 18.dp else 4.dp,
                        bottomEnd = if (turn.fromUser) 4.dp else 18.dp
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!turn.fromUser && turn.usedHighThinking) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = StatusAvailable, modifier = Modifier.size(12.dp))
                    Text(
                        "High Thinking · Grounded",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = StatusAvailable
                    )
                }
            }
            Text(
                text = turn.text.replace("**", ""),
                style = MaterialTheme.typography.bodyMedium,
                color = if (turn.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
