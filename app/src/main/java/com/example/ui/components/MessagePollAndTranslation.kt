package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.Message
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatTeal

sealed interface MessageTranslationUiState {
    data object Loading : MessageTranslationUiState
    data class Translated(
        val detectedSourceLanguage: String,
        val targetLanguage: String,
        val translatedText: String,
        val showOriginal: Boolean = false
    ) : MessageTranslationUiState
    data class Error(val message: String) : MessageTranslationUiState
}

@Composable
fun PollCardContent(
    message: Message,
    currentUserId: String,
    isOutgoing: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    questionText: AnnotatedString,
    optionTextBuilder: (String) -> AnnotatedString,
    onVoteOption: (Int) -> Unit,
    onClosePoll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalVotes = message.totalPollVotes()
    val uniqueVoters = message.uniquePollVoterCount()
    val accentColor = if (isOutgoing) textColor else SatElectricBlue
    val trackColor = if (isOutgoing) textColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    val fillColor = if (isOutgoing) textColor.copy(alpha = 0.28f) else SatElectricBlue.copy(alpha = 0.2f)
    val selectedBorderColor = if (isOutgoing) textColor.copy(alpha = 0.7f) else SatElectricBlue

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
            .testTag("poll_card_${message.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Poll,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.poll_badge),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (message.pollClosed) {
                    secondaryTextColor.copy(alpha = 0.18f)
                } else {
                    accentColor.copy(alpha = 0.14f)
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.pollClosed) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = secondaryTextColor,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = when {
                            message.pollClosed -> stringResource(R.string.poll_closed_badge)
                            message.pollAllowMultiple -> stringResource(R.string.poll_multi_choice_badge)
                            else -> stringResource(R.string.poll_single_choice_badge)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (message.pollClosed) secondaryTextColor else accentColor
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = questionText,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = textColor,
            modifier = Modifier.testTag("poll_question_${message.id}")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            message.pollOptions.forEachIndexed { index, optionLabel ->
                val optionVotes = message.getPollOptionVoteCount(index)
                val userSelected = message.hasUserVotedOption(currentUserId, index)
                val rawFraction = if (totalVotes > 0) optionVotes.toFloat() / totalVotes.toFloat() else 0f
                val animatedFraction by animateFloatAsState(
                    targetValue = rawFraction.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 320),
                    label = "poll_progress_${message.id}_$index"
                )
                val percent = (rawFraction * 100f).toInt()
                val showResults = totalVotes > 0 || message.pollClosed

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = trackColor,
                    border = BorderStroke(
                        width = if (userSelected) 1.5.dp else 1.dp,
                        color = if (userSelected) selectedBorderColor else textColor.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !message.pollClosed && !message.deleted) {
                            onVoteOption(index)
                        }
                        .testTag("poll_option_${message.id}_$index")
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .fillMaxHeight()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (showResults) animatedFraction else 0f)
                                    .fillMaxHeight()
                                    .background(
                                        if (userSelected) fillColor.copy(alpha = (fillColor.alpha + 0.12f).coerceAtMost(0.45f))
                                        else fillColor
                                    )
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    userSelected -> Icons.Default.CheckCircle
                                    message.pollAllowMultiple -> Icons.Default.CheckBoxOutlineBlank
                                    else -> Icons.Default.RadioButtonUnchecked
                                },
                                contentDescription = if (userSelected) "Selected option" else "Vote for option",
                                tint = if (userSelected) {
                                    if (isOutgoing) textColor else SatTeal
                                } else {
                                    secondaryTextColor
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = optionTextBuilder(optionLabel),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (userSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = textColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (showResults) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$optionVotes • $percent%",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (userSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (userSelected) textColor else secondaryTextColor
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val summary = when {
                totalVotes == 0 -> stringResource(R.string.poll_votes_summary_zero)
                message.pollAllowMultiple -> {
                    val votePart = if (totalVotes == 1) stringResource(R.string.poll_votes_summary_single)
                    else stringResource(R.string.poll_votes_summary_multi, totalVotes)
                    val voterPart = if (uniqueVoters == 1) stringResource(R.string.poll_voters_summary_single)
                    else stringResource(R.string.poll_voters_summary_multi, uniqueVoters)
                    "$votePart • $voterPart"
                }
                totalVotes == 1 -> stringResource(R.string.poll_votes_summary_single)
                else -> stringResource(R.string.poll_votes_summary_multi, totalVotes)
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = secondaryTextColor,
                modifier = Modifier.testTag("poll_votes_summary_${message.id}")
            )

            if (isOutgoing && !message.pollClosed && !message.deleted) {
                TextButton(
                    onClick = onClosePoll,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("poll_close_button_${message.id}")
                ) {
                    Text(
                        text = stringResource(R.string.poll_close_action),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor
                    )
                }
            }
        }
    }
}

@Composable
fun MessageTranslationInlineBlock(
    messageId: String,
    state: MessageTranslationUiState,
    isOutgoing: Boolean,
    textColor: Color,
    secondaryTextColor: Color,
    onToggleShowOriginal: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = if (isOutgoing) textColor else SatElectricBlue
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("translation_block_$messageId")
    ) {
        HorizontalDivider(
            color = textColor.copy(alpha = 0.16f),
            thickness = 0.8.dp
        )
        Spacer(modifier = Modifier.height(5.dp))
        when (state) {
            MessageTranslationUiState.Loading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.translate_loading),
                        style = MaterialTheme.typography.labelSmall,
                        fontStyle = FontStyle.Italic,
                        color = secondaryTextColor
                    )
                }
            }
            is MessageTranslationUiState.Translated -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${state.detectedSourceLanguage} → ${state.targetLanguage}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = secondaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (state.showOriginal) {
                            stringResource(R.string.translate_show_translation)
                        } else {
                            stringResource(R.string.translate_show_original)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleShowOriginal)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("toggle_translation_$messageId")
                    )
                }
                if (!state.showOriginal) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.translatedText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor,
                        modifier = Modifier.testTag("translated_text_$messageId")
                    )
                }
            }
            is MessageTranslationUiState.Error -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOutgoing) textColor.copy(alpha = 0.9f) else MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(R.string.translate_retry),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("retry_translation_$messageId")
                    )
                }
            }
        }
    }
}
