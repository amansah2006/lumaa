package com.example.ui.screens

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.AiCaptionUiState
import com.example.data.EditorialShowcase
import com.example.data.ImageUtils
import com.example.data.LUMA_CATEGORIES
import com.example.data.LUMA_MOODS
import com.example.data.MediaFilter
import com.example.ui.components.LumaVideoPlayer
import com.example.ui.theme.LumaAiGradient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreatePostScreen(
    initialMode: String = "POST",
    initialTemplateKey: String? = null,
    aiCaptionState: AiCaptionUiState,
    isPublishing: Boolean,
    onGenerateAiCaptions: (Bitmap?, String, String, String) -> Unit,
    onResetAiCaptions: () -> Unit,
    onPublish: (
        bitmap: Bitmap?,
        videoUri: Uri?,
        templateKey: String?,
        filterId: String,
        caption: String,
        location: String,
        tags: List<String>,
        category: String,
        mode: String,
        audioLabel: String?,
    ) -> Unit,
    onClose: () -> Unit,
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedVideoUriString by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedVideoUri = selectedVideoUriString?.let(Uri::parse)
    var previewMuted by remember { mutableStateOf(false) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTemplateKey by rememberSaveable(initialTemplateKey) { mutableStateOf(initialTemplateKey) }
    var selectedFilter by remember { mutableStateOf(MediaFilter.ORIGINAL) }
    var filterIntensity by remember { mutableFloatStateOf(0.85f) }
    var caption by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("Minimal") }
    var selectedMood by rememberSaveable { mutableStateOf("Minimal") }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var audioLabel by rememberSaveable { mutableStateOf("Original Ambient Audio · Luma") }
    var loadingImage by remember { mutableStateOf(false) }

    LaunchedEffect(initialTemplateKey) {
        if (initialTemplateKey != null && selectedBitmap == null) {
            val resId = EditorialShowcase.drawableForTemplate(initialTemplateKey)
            if (resId != null) {
                selectedBitmap = ImageUtils.decodeDrawableBitmap(context, resId)
            }
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            loadingImage = true
            onResetAiCaptions()
            scope.launch {
                val mime = context.contentResolver.getType(uri).orEmpty()
                if (mime.startsWith("video/")) {
                    selectedVideoUriString = uri.toString()
                    selectedTemplateKey = null
                    selectedBitmap = withContext(Dispatchers.IO) {
                        runCatching {
                            val retriever = MediaMetadataRetriever()
                            try {
                                retriever.setDataSource(context, uri)
                                retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                    ?: retriever.getFrameAtTime(-1L)
                            } finally {
                                runCatching { retriever.release() }
                            }
                        }.getOrNull()
                    }
                } else {
                    selectedVideoUriString = null
                    selectedBitmap = ImageUtils.decodeResizedBitmap(context, uri, maxEdgePx = 920)
                    selectedTemplateKey = null
                }
                loadingImage = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val capturedUri = pendingCameraUriString?.let(Uri::parse)
        pendingCameraUriString = null
        if (success && capturedUri != null) {
            loadingImage = true
            onResetAiCaptions()
            scope.launch {
                selectedVideoUriString = null
                selectedTemplateKey = null
                selectedBitmap = ImageUtils.decodeResizedBitmap(context, capturedUri, maxEdgePx = 920)
                if (selectedBitmap == null) {
                    onNotify("Couldn't load captured photo.")
                }
                loadingImage = false
            }
        }
    }

    fun launchCamera() {
        runCatching {
            val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
            val photoFile = File(cameraDir, "luma_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            pendingCameraUriString = uri.toString()
            cameraLauncher.launch(uri)
        }.onFailure {
            pendingCameraUriString = null
            onNotify("Camera is unavailable on this device.")
        }
    }

    fun launchGalleryPicker() {
        val mediaType = if (mode == "REEL") {
            ActivityResultContracts.PickVisualMedia.ImageAndVideo
        } else {
            ActivityResultContracts.PickVisualMedia.ImageOnly
        }
        runCatching {
            mediaPicker.launch(PickVisualMediaRequest(mediaType))
        }.onFailure {
            onNotify("Media picker is unavailable on this device.")
        }
    }

    val hasMedia = selectedBitmap != null || selectedVideoUri != null || selectedTemplateKey != null
    val previewFilter = remember(selectedFilter, filterIntensity) {
        ImageUtils.composeColorFilter(selectedFilter, filterIntensity)
    }
    val templateRes = remember(selectedTemplateKey) {
        EditorialShowcase.drawableForTemplate(selectedTemplateKey)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("create_close_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close creator")
                }
                Text(
                    text = when (mode) {
                        "REEL" -> "New Reel"
                        "STORY" -> "New Story"
                        else -> "New Post"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Button(
                onClick = {
                    val baseTags = selectedTags.toMutableSet()
                    Regex("#([a-zA-Z0-9_]+)").findAll(caption).forEach {
                        baseTags.add(it.groupValues[1].lowercase())
                    }
                    scope.launch {
                        val useLightweightTemplate = selectedVideoUri == null && selectedTemplateKey != null &&
                            (selectedFilter == MediaFilter.ORIGINAL || kotlin.math.abs(filterIntensity - 0.85f) < 0.05f)
                        val finalBmp = if (selectedVideoUri != null || useLightweightTemplate) {
                            null
                        } else {
                            selectedBitmap?.let { bmp ->
                                withContext(Dispatchers.Default) {
                                    ImageUtils.applyFilterToBitmap(bmp, selectedFilter, filterIntensity)
                                }
                            }
                        }
                        onPublish(
                            finalBmp,
                            selectedVideoUri,
                            selectedTemplateKey,
                            selectedFilter.id,
                            caption,
                            location,
                            baseTags.toList(),
                            selectedCategory,
                            mode,
                            if (mode == "REEL") audioLabel else null,
                        )
                    }
                },
                enabled = hasMedia && !isPublishing,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .padding(end = 8.dp)
                    .testTag("publish_button")
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Sharing")
                } else {
                    Text("Share")
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Mode Switcher (Post / Reel / Story)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("POST" to "Post", "REEL" to "Reel", "STORY" to "Story").forEach { (key, label) ->
                    val active = mode == key
                    Surface(
                        color = if (active) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        shadowElevation = if (active) 2.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clickable {
                                mode = key
                                if (key != "REEL" && selectedVideoUri != null) {
                                    selectedVideoUriString = null
                                    selectedBitmap = null
                                }
                            }
                            .testTag("mode_${key.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Media Preview / Picker Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (mode == "POST") 4f / 4.2f else 4f / 4.8f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable {
                        if (selectedVideoUri != null) previewMuted = !previewMuted
                        else launchGalleryPicker()
                    }
                    .testTag("photo_picker_area"),
                contentAlignment = Alignment.Center
            ) {
                when {
                    loadingImage -> CircularProgressIndicator()
                    selectedVideoUri != null -> {
                        LumaVideoPlayer(
                            videoUri = selectedVideoUri.toString(),
                            isPlaying = true,
                            isMuted = previewMuted,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.58f))
                                .clickable { previewMuted = !previewMuted },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (previewMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (previewMuted) "Unmute video" else "Mute video",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    selectedBitmap != null -> Image(
                        bitmap = remember(selectedBitmap) { selectedBitmap!!.asImageBitmap() },
                        contentDescription = "Selected photo preview",
                        contentScale = ContentScale.Crop,
                        colorFilter = previewFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                    templateRes != null -> Image(
                        painter = painterResource(templateRes),
                        contentDescription = "Selected template preview",
                        contentScale = ContentScale.Crop,
                        colorFilter = previewFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                    else -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (mode == "REEL") "Choose a video or photo for your reel" else "Choose a photo or snap with camera",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "No broad storage permission required",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Gallery + Camera + Sample Templates Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { launchGalleryPicker() },
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("choose_photo_button")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (hasMedia) "Gallery" else if (mode == "REEL") "Pick media" else "Pick photo")
                }

                OutlinedButton(
                    onClick = { launchCamera() },
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("camera_capture_button")
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Camera")
                }

                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(EditorialShowcase.featuredTemplates) { (tplKey, cat) ->
                        val res = EditorialShowcase.drawableForTemplate(tplKey) ?: return@items
                        val isChosen = selectedTemplateKey == tplKey && selectedVideoUri == null
                        Image(
                            painter = painterResource(res),
                            contentDescription = "Sample $cat",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .then(
                                    if (isChosen) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                                    else Modifier
                                )
                                .clickable {
                                    scope.launch {
                                        selectedVideoUriString = null
                                        selectedTemplateKey = tplKey
                                        selectedCategory = cat
                                        selectedBitmap = ImageUtils.decodeDrawableBitmap(context, res)
                                        onResetAiCaptions()
                                    }
                                }
                        )
                    }
                }
            }

            // Live Filter Strip (photo mode)
            AnimatedVisibility(visible = hasMedia && selectedVideoUri == null) {
                Column {
                    Text(
                        text = "Filters",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        items(MediaFilter.entries) { filter ->
                            val isSelected = selectedFilter == filter
                            val thumbColorFilter = remember(filter) {
                                ImageUtils.composeColorFilter(filter, 0.9f)
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { selectedFilter = filter }
                                    .testTag("filter_${filter.id}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .then(
                                            if (isSelected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                                            else Modifier
                                        )
                                ) {
                                    if (selectedBitmap != null) {
                                        Image(
                                            bitmap = remember(selectedBitmap) { selectedBitmap!!.asImageBitmap() },
                                            contentDescription = filter.label,
                                            contentScale = ContentScale.Crop,
                                            colorFilter = thumbColorFilter,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else if (templateRes != null) {
                                        Image(
                                            painter = painterResource(templateRes),
                                            contentDescription = filter.label,
                                            contentScale = ContentScale.Crop,
                                            colorFilter = thumbColorFilter,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }

                    if (selectedFilter != MediaFilter.ORIGINAL) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Text(
                                text = "Intensity",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(
                                value = filterIntensity,
                                onValueChange = { filterIntensity = it },
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                            )
                            Text(
                                text = "${(filterIntensity * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // AI Caption & Hashtag Studio
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Brush.linearGradient(LumaAiGradient), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Caption & Hashtag Studio",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Analyzes your photo to craft tailored options",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LUMA_MOODS) { mood ->
                            FilterChip(
                                selected = selectedMood == mood,
                                onClick = { selectedMood = mood },
                                label = { Text(mood) },
                                shape = RoundedCornerShape(16.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                                border = null,
                            )
                        }
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                val sourceBmp = selectedBitmap ?: templateRes?.let { resId ->
                                    ImageUtils.decodeDrawableBitmap(context, resId)
                                }
                                val filtered = sourceBmp?.let {
                                    withContext(Dispatchers.Default) {
                                        ImageUtils.applyFilterToBitmap(it, selectedFilter, filterIntensity)
                                    }
                                }
                                onGenerateAiCaptions(filtered, selectedMood, selectedCategory, location)
                            }
                        },
                        enabled = hasMedia && aiCaptionState !is AiCaptionUiState.Loading,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_ai_caption_button")
                    ) {
                        if (aiCaptionState is AiCaptionUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onSecondary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Crafting captions...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Suggest captions & hashtags")
                        }
                    }

                    when (aiCaptionState) {
                        is AiCaptionUiState.Success -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Tap a caption to apply",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                aiCaptionState.result.captions.forEachIndexed { idx, option ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { caption = option }
                                            .testTag("ai_caption_option_$idx")
                                    ) {
                                        Text(
                                            text = option,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                                if (aiCaptionState.result.hashtags.isNotEmpty()) {
                                    Text(
                                        text = "Hashtags",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        aiCaptionState.result.hashtags.forEach { tag ->
                                            val chosen = tag in selectedTags
                                            FilterChip(
                                                selected = chosen,
                                                onClick = {
                                                    selectedTags = if (chosen) selectedTags - tag else selectedTags + tag
                                                },
                                                label = { Text("#$tag") },
                                                leadingIcon = if (chosen) {
                                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                                } else null,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        is AiCaptionUiState.Error -> {
                            Text(
                                text = aiCaptionState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        else -> Unit
                    }
                }
            }

            // Caption Input
            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 2200) caption = it },
                label = { Text(if (mode == "STORY") "Story note (optional)" else "Write a caption") },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("caption_input")
            )

            if (mode != "STORY") {
                OutlinedTextField(
                    value = location,
                    onValueChange = { if (it.length <= 80) location = it },
                    label = { Text("Add location") },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("location_input")
                )

                if (mode == "REEL") {
                    OutlinedTextField(
                        value = audioLabel,
                        onValueChange = { if (it.length <= 100) audioLabel = it },
                        label = { Text("Ambient audio label") },
                        leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LUMA_CATEGORIES.filter { it != "All" }) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
