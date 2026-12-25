package com.espressoprofessor.app.ui.screens.beandetail

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.espressoprofessor.app.data.local.entity.BeanStatus
import com.espressoprofessor.app.data.local.entity.Shot
import com.espressoprofessor.app.data.storage.ImageStorageManager
import com.espressoprofessor.app.domain.engine.FreshnessStatus
import com.espressoprofessor.app.domain.model.formatBrewRatioGerman
import com.espressoprofessor.app.domain.model.formatDaysOffRoastGerman
import com.espressoprofessor.app.domain.model.formatGermanDate
import com.espressoprofessor.app.domain.model.formatDoseSummaryGerman
import com.espressoprofessor.app.domain.model.formatGramsGerman
import com.espressoprofessor.app.domain.model.formatShotTimestampGerman
import com.espressoprofessor.app.domain.model.formatTemperature
import com.espressoprofessor.app.domain.model.tasteScoreLabel
import com.espressoprofessor.app.ui.components.BeanAvatar
import com.espressoprofessor.app.ui.components.ReactivateBeanDialog
import com.espressoprofessor.app.ui.components.ShotProgressionChart
import com.espressoprofessor.app.ui.theme.BalancedSage
import com.espressoprofessor.app.ui.theme.BitterTerracotta
import com.espressoprofessor.app.ui.theme.SourAmber
import com.espressoprofessor.app.ui.theme.WarningAmber

@Composable
fun BeanDetailScreen(
    viewModel: BeanDetailViewModel,
    imageStorageManager: ImageStorageManager,
    onBack: () -> Unit,
    onEditBean: (Long) -> Unit,
    onLogShot: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteBeanConfirm by remember { mutableStateOf(false) }
    var showReactivateDialog by remember { mutableStateOf(false) }
    var shotToDelete by remember { mutableStateOf<Shot?>(null) }

    val bean = uiState.bean

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Zurück"
                        )
                    }
                    Text(
                        text = bean?.name ?: "Bohnen-Detail",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (bean != null) {
                    Row {
                        IconButton(onClick = { onEditBean(bean.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Bohne bearbeiten"
                            )
                        }
                        IconButton(onClick = { showDeleteBeanConfirm = true }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Bohne löschen",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (bean != null) {
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (bean.status == BeanStatus.ARCHIVED) {
                            OutlinedButton(
                                onClick = { showReactivateDialog = true },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp)
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Wieder im Hopper")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { viewModel.archiveBean() },
                                shape = CircleShape,
                                modifier = Modifier.height(56.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            ) {
                                Icon(Icons.Rounded.Archive, contentDescription = "Archivieren")
                            }
                        }

                        Button(
                            onClick = { onLogShot(bean.id) },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(56.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "+ Shot",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (!uiState.isLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        if (bean == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Bohne nicht gefunden.")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp)
        ) {
            // Hero Header Card
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BeanAvatar(
                                roaster = bean.roaster,
                                name = bean.name,
                                imagePath = bean.imagePath,
                                imageStorageManager = imageStorageManager,
                                size = 86.dp,
                                cornerRadius = 22.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = bean.roaster,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = bean.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                                    ) {
                                        Text(
                                            text = bean.roastLevel.labelDe,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = if (bean.status == BeanStatus.ACTIVE_HOPPER) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        }
                                    ) {
                                        Text(
                                            text = bean.status.labelDe,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (bean.status == BeanStatus.ACTIVE_HOPPER) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        val roastInfo = buildString {
                            bean.roastDate?.let {
                                append("Röstdatum: ${formatGermanDate(it)}")
                            }
                            formatDaysOffRoastGerman(uiState.daysOffRoast)?.let { age ->
                                if (isNotEmpty()) append(" · ")
                                append(age)
                            }
                        }
                        if (roastInfo.isNotEmpty()) {
                            Text(
                                text = roastInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (!bean.tastingNotes.isNullOrBlank()) {
                            Text(
                                text = "Noten: ${bean.tastingNotes}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (uiState.freshnessHint != null &&
                            (uiState.freshnessStatus == FreshnessStatus.TOO_FRESH ||
                                uiState.freshnessStatus == FreshnessStatus.OLD)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = WarningAmber.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = WarningAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = uiState.freshnessHint!!,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // God Shot Highlight
            uiState.godShot?.let { gs ->
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Gespeicherter God Shot",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "IB ${gs.innerBurr} · Mahlgrad ${gs.grindSize} · ${gs.basketType.labelDe} · Temp ${formatTemperature(gs.temperature)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${formatDoseSummaryGerman(gs.doseGrams, gs.grindTimeSeconds)} → ${formatGramsGerman(gs.yieldGrams)} (${formatBrewRatioGerman(gs.brewRatio)}) in ${gs.brewTimeSeconds} s",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Progression Chart
            if (uiState.shots.isNotEmpty()) {
                item {
                    ShotProgressionChart(shots = uiState.shots)
                }
            }

            item {
                Text(
                    text = "Shot-Historie (${uiState.shots.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (uiState.shots.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Noch keine Bezüge erfasst. Tippe unten auf „+ Shot“, um deinen ersten Bezug in 10 Sekunden zu loggen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.shots, key = { it.id }) { shot ->
                    ShotHistoryCard(
                        shot = shot,
                        roastDate = bean.roastDate,
                        onSetGodShot = { viewModel.setGodShot(shot.id) },
                        onDeleteShot = { shotToDelete = shot }
                    )
                }
            }
        }
    }

    if (showDeleteBeanConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteBeanConfirm = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Bohne löschen?") },
            text = {
                Text("Die Bohne und alle zugehörigen Bezüge werden dauerhaft gelöscht.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteBeanConfirm = false
                        viewModel.deleteBean(onBack)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = CircleShape
                ) {
                    Text("Löschen")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteBeanConfirm = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    shotToDelete?.let { targetShot ->
        AlertDialog(
            onDismissRequest = { shotToDelete = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Bezug löschen?") },
            text = { Text("Dieser einzelne Espresso-Bezug wird entfernt.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteShot(targetShot)
                        shotToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    shape = CircleShape
                ) {
                    Text("Löschen")
                }
            },
            dismissButton = {
                TextButton(onClick = { shotToDelete = null }) {
                    Text("Abbrechen")
                }
            }
        )
    }

    if (showReactivateDialog) {
        uiState.toSummary()?.let { summary ->
            ReactivateBeanDialog(
                summary = summary,
                onDismiss = { showReactivateDialog = false },
                onConfirm = { newDate ->
                    viewModel.reactivateBean(newDate)
                    showReactivateDialog = false
                }
            )
        }
    }
}

@Composable
private fun ShotHistoryCard(
    shot: Shot,
    roastDate: java.time.LocalDate?,
    onSetGodShot: () -> Unit,
    onDeleteShot: () -> Unit
) {
    val tasteColor = when {
        shot.tasteScore <= -2 -> SourAmber
        shot.tasteScore in -1..1 -> BalancedSage
        else -> BitterTerracotta
    }
    val days = shot.daysOffRoast(roastDate)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (shot.isGodShot) 1.5.dp else 1.dp,
            color = if (shot.isGodShot) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val timestampText = formatShotTimestampGerman(shot.timestamp)
                val metaText = if (days != null) "$timestampText · Tag $days" else timestampText
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSetGodShot,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (shot.isGodShot) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = "Als God Shot festlegen",
                            tint = if (shot.isGodShot) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(
                        onClick = onDeleteShot,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Bezug löschen",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MG ${shot.grindSize} · ${formatDoseSummaryGerman(shot.doseGrams, shot.grindTimeSeconds)} → ${formatGramsGerman(shot.yieldGrams)} (${formatBrewRatioGerman(shot.brewRatio)}) · ${shot.brewTimeSeconds} s",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = CircleShape,
                    color = tasteColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = tasteScoreLabel(shot.tasteScore),
                        style = MaterialTheme.typography.labelSmall,
                        color = tasteColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "IB ${shot.innerBurr} · ${shot.basketType.labelDe} · Temp ${formatTemperature(shot.temperature)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (shot.recommendation.isNotBlank()) {
                Text(
                    text = shot.recommendation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!shot.notes.isNullOrBlank()) {
                Text(
                    text = "Notiz: ${shot.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
