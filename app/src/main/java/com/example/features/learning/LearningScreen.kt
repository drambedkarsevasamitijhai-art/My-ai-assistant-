package com.example.features.learning

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.AiExecutionResult
import com.example.core.common.CommandCenterViewModel
import com.example.core.database.StudyCardEntity
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.SectionHeader
import com.example.core.design.StatusPill
import com.example.core.design.StudioTopBar
import kotlinx.coroutines.launch

@Composable
fun LearningScreen(
    viewModel: CommandCenterViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val scope = rememberCoroutineScope()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val cards by viewModel.repository.studyCards.collectAsStateWithLifecycle(initialValue = emptyList())

    var activeTab by remember { mutableStateOf("Flashcards") }
    var topicInput by remember { mutableStateOf("") }
    var cardQuestion by remember { mutableStateOf("") }
    var cardAnswer by remember { mutableStateOf("") }
    var explanationOutput by remember { mutableStateOf("") }
    var flippedCardIds by remember { mutableStateOf(setOf<Long>()) }
    var quizIndex by remember { mutableIntStateOf(0) }
    var quizScore by remember { mutableIntStateOf(0) }
    var quizAnswered by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val masteredCount = cards.count { it.masteryCount >= 2 }
    val masteryProgress = if (cards.isEmpty()) 0f else masteredCount.toFloat() / cards.size

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = "LEARNING STUDIO",
            subtitle = "Flashcards, Quizzes & AI Tutor",
            onBack = onBack,
            statusLabel = "${cards.size} CARDS"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Progress Card
            item {
                HolographicPanel(accentColor = colors.cyberCyan) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Mastery Progress", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                        Text("$masteredCount / ${cards.size} mastered", style = MaterialTheme.typography.labelMedium, color = colors.cyberCyan)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { masteryProgress },
                        modifier = Modifier.fillMaxWidth(),
                        color = colors.success
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Flashcards", "Practice Quiz", "Topic Tutor").forEach { tab ->
                            FilterChip(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                label = { Text(tab) }
                            )
                        }
                    }
                }
            }

            if (statusMsg != null) {
                item { StatusPill(label = statusMsg!!, color = colors.goldenCircuit) }
            }

            when (activeTab) {
                "Flashcards" -> {
                    item {
                        HolographicPanel(accentColor = colors.electricViolet) {
                            Text("Create Study Flashcard", style = MaterialTheme.typography.titleSmall, color = colors.softWhite)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = cardQuestion,
                                onValueChange = { cardQuestion = it },
                                label = { Text("Question / Prompt") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("study_question_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = cardAnswer,
                                onValueChange = { cardAnswer = it },
                                label = { Text("Answer / Concept") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("study_answer_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (cardQuestion.isBlank() || cardAnswer.isBlank()) return@Button
                                    scope.launch {
                                        viewModel.repository.addStudyCard(
                                            StudyCardEntity(
                                                deckName = "Core Deck",
                                                question = cardQuestion.trim(),
                                                answer = cardAnswer.trim()
                                            )
                                        )
                                        cardQuestion = ""
                                        cardAnswer = ""
                                        statusMsg = "Flashcard saved to Room study vault."
                                    }
                                },
                                enabled = cardQuestion.isNotBlank() && cardAnswer.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_flashcard_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Flashcard")
                            }
                        }
                    }

                    if (cards.isEmpty()) {
                        item {
                            HolographicPanel(accentColor = colors.borderSubtle) {
                                Text("No flashcards yet. Add one above to begin spaced repetition.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            }
                        }
                    } else {
                        items(cards, key = { it.id }) { card ->
                            val isFlipped = flippedCardIds.contains(card.id)
                            HolographicPanel(
                                accentColor = if (card.masteryCount >= 2) colors.success else colors.goldenCircuit,
                                onClick = {
                                    flippedCardIds = if (isFlipped) flippedCardIds - card.id else flippedCardIds + card.id
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(
                                        label = if (isFlipped) "ANSWER" else "QUESTION (TAP TO FLIP)",
                                        color = if (isFlipped) colors.success else colors.cyberCyan
                                    )
                                    IconButton(onClick = {
                                        scope.launch { viewModel.repository.deleteStudyCard(card.id) }
                                    }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete card", tint = colors.mutedText)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isFlipped) card.answer else card.question,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.softWhite
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            viewModel.repository.updateStudyCard(card.copy(masteryCount = card.masteryCount + 1))
                                        }
                                    }
                                ) {
                                    Text("Mark Reviewed (${card.masteryCount}x)")
                                }
                            }
                        }
                    }
                }
                "Practice Quiz" -> {
                    item {
                        HolographicPanel(accentColor = colors.goldenCircuit) {
                            if (cards.isEmpty()) {
                                Text("Add at least 1 flashcard to run a practice test.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            } else {
                                val current = cards[quizIndex % cards.size]
                                Text("Question ${(quizIndex % cards.size) + 1} of ${cards.size} • Score: $quizScore", style = MaterialTheme.typography.labelMedium, color = colors.goldenCircuit)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(current.question, style = MaterialTheme.typography.titleMedium, color = colors.softWhite)
                                Spacer(modifier = Modifier.height(10.dp))
                                if (quizAnswered) {
                                    Text("Answer: ${current.answer}", style = MaterialTheme.typography.bodyMedium, color = colors.success)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            quizScore += 1
                                            quizIndex += 1
                                            quizAnswered = false
                                        }, modifier = Modifier.weight(1f)) { Text("I Got It Right") }
                                        OutlinedButton(onClick = {
                                            quizIndex += 1
                                            quizAnswered = false
                                        }, modifier = Modifier.weight(1f)) { Text("Needs Review") }
                                    }
                                } else {
                                    Button(onClick = { quizAnswered = true }, modifier = Modifier.fillMaxWidth()) {
                                        Text("Reveal Answer & Self-Grade")
                                    }
                                }
                            }
                        }
                    }
                }
                "Topic Tutor" -> {
                    item {
                        HolographicPanel(accentColor = colors.cyberCyan) {
                            OutlinedTextField(
                                value = topicInput,
                                onValueChange = { topicInput = it },
                                label = { Text("Topic for Explanation & MCQ Generation") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (topicInput.isBlank()) return@Button
                                    scope.launch {
                                        isBusy = true
                                        val res = viewModel.aiEngine.generateText(
                                            prompt = "Explain '$topicInput' clearly, then provide 3 concise MCQ practice questions with answers.",
                                            systemInstruction = "Act as an expert computer science and STEM tutor.",
                                            prefs = prefs
                                        )
                                        when (res) {
                                            is AiExecutionResult.Success -> {
                                                explanationOutput = res.text
                                                statusMsg = "Generated via ${res.providerLabel}"
                                            }
                                            is AiExecutionResult.ConsentRequired -> statusMsg = res.reason
                                            is AiExecutionResult.OfflineOrUnavailable -> statusMsg = res.reason
                                            is AiExecutionResult.Error -> statusMsg = res.message
                                        }
                                        isBusy = false
                                    }
                                },
                                enabled = topicInput.isNotBlank() && !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.cyberCyan, contentColor = colors.primaryBg),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Generate Lesson & MCQs")
                            }
                            if (isBusy) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            if (explanationOutput.isNotBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                SectionHeader(title = "Tutor Output", accent = colors.electricViolet)
                                Text(explanationOutput, style = MaterialTheme.typography.bodyMedium, color = colors.softWhite)
                            }
                        }
                    }
                }
            }
        }
    }
}
