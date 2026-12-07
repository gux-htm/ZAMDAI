package com.zamdai.app.ui.screens.gallery

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.zamdai.app.data.local.GalleryMediaEntity
import com.zamdai.app.ui.components.BuddyMood
import com.zamdai.app.ui.components.DoodleBuddyAvatar
import com.zamdai.app.ui.components.DoodleButton
import com.zamdai.app.ui.components.DoodleCard
import com.zamdai.app.ui.components.DoodleCatBadge
import com.zamdai.app.ui.components.DoodleOutlinedButton
import com.zamdai.app.ui.components.DoodlePill
import com.zamdai.app.ui.components.formatRelativeTime
import com.zamdai.app.ui.components.sketchbookPaper
import com.zamdai.app.ui.theme.LocalZamdaiColors
import com.zamdai.app.ui.viewmodel.WorkspaceViewModel
import java.io.File

@Composable
fun GalleryScreen(
    viewModel: WorkspaceViewModel,
    onCreateImageInChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mediaItems by viewModel.galleryMedia.collectAsStateWithLifecycle()
    val extended = LocalZamdaiColors.current
    val context = LocalContext.current
    var inspecting by remember { mutableStateOf<GalleryMediaEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .sketchbookPaper()
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    DoodleCatBadge(size = 40.dp)
                    Column {
                        Text(
                            text = "Gallery",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${mediaItems.size} saved sketch(es) · private on device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (mediaItems.isNotEmpty()) {
                    DoodlePill(
                        onClick = viewModel::clearGallery,
                        unselectedColor = extended.blushSoft,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("gallery_clear_all_button"),
                    ) {
                        Text("Clear all", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (mediaItems.isEmpty()) {
                DoodleCard(
                    containerColor = MaterialTheme.colorScheme.surface,
                    shadowOffset = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            DoodleBuddyAvatar(size = 44.dp, mood = BuddyMood.HAPPY)
                            Text(
                                text = "Your sketch wall is empty!",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                        }
                        Text(
                            text = "Tap Draw Image in Chat with any OpenAI-compatible image provider to create artwork or doodles straight into your private Gallery.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        DoodleButton(
                            onClick = onCreateImageInChat,
                            containerColor = extended.blushSoft,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("gallery_open_image_mode_button"),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create an Image in Chat", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(mediaItems, key = { it.id }) { item ->
                        // Polaroid / sticker sketchbook frame
                        DoodleCard(
                            containerColor = MaterialTheme.colorScheme.surface,
                            shadowOffset = 3.5.dp,
                            cornerRadius = 18.dp,
                            onClick = { inspecting = item },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(7.dp)) {
                                AsyncImage(
                                    model = File(item.filePath),
                                    contentDescription = item.prompt,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = item.prompt,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${item.modelName} · ${formatRelativeTime(item.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspecting?.let { item ->
        Dialog(
            onDismissRequest = { inspecting = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            DoodleCard(
                containerColor = MaterialTheme.colorScheme.surface,
                shadowOffset = 4.dp,
                cornerRadius = 22.dp,
                modifier = Modifier
                    .padding(18.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.modelName,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        IconButton(onClick = { inspecting = null }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close preview")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, extended.inkBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        AsyncImage(
                            model = File(item.filePath),
                            contentDescription = item.prompt,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                        )
                    }
                    Text(
                        text = item.prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${item.width} × ${item.height} · ${formatRelativeTime(item.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DoodleOutlinedButton(
                            onClick = { shareImageFile(context, File(item.filePath)) },
                            containerColor = extended.accentSoft,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", style = MaterialTheme.typography.labelLarge)
                        }
                        DoodleOutlinedButton(
                            onClick = {
                                viewModel.deleteGalleryMedia(item)
                                inspecting = null
                            },
                            containerColor = extended.blushSoft,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

private fun shareImageFile(context: Context, file: File) {
    if (!file.exists()) return
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share generated image"))
}
