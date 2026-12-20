package com.example.features.content

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.components.ui.*
import com.example.domain.LookbookPost
import com.example.domain.PromoBanner
import com.example.lib.Formatters

@Composable
fun BannersScreen(
    banners: List<PromoBanner>,
    canManageMarketing: Boolean,
    onUpsertBanner: (PromoBanner) -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("banners_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Storefront Banners", style = MaterialTheme.typography.headlineMedium)
                    Text("Scheduled homepage & app hero banners", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canManageMarketing) {
                    AppButton("Schedule Banner", icon = Icons.Outlined.Add, onClick = { showCreate = true })
                }
            }
        }
        items(banners, key = { it.id }) { banner ->
            SectionCard {
                when {
                    banner.customImageUri != null -> AsyncImage(
                        model = banner.customImageUri,
                        contentDescription = banner.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(130.dp).clip(MaterialTheme.shapes.small),
                    )
                    banner.imageRes != null -> Image(
                        painter = painterResource(id = banner.imageRes),
                        contentDescription = banner.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(130.dp).clip(MaterialTheme.shapes.small),
                    )
                    else -> ImagePlaceholder("Banner Artwork", Modifier.fillMaxWidth().height(130.dp))
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(banner.title, style = MaterialTheme.typography.titleMedium)
                        Text(banner.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "${Formatters.formatDate(banner.startDateMillis)} – ${Formatters.formatDate(banner.endDateMillis)} • ${banner.targetCollection}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    StatusBadge(if (banner.active) "Live" else "Scheduled", if (banner.active) BadgeTone.SUCCESS else BadgeTone.WARNING)
                }
            }
        }
    }

    if (showCreate) {
        var title by remember { mutableStateOf("") }
        var subtitle by remember { mutableStateOf("") }
        var collection by remember { mutableStateOf("Summer Linen '26") }
        var imageUri by remember { mutableStateOf<String?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) imageUri = uri.toString()
        }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Schedule Store Banner") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (imageUri != null) {
                        AsyncImage(model = imageUri, contentDescription = "Banner preview", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(100.dp).clip(MaterialTheme.shapes.small))
                    } else {
                        ImagePlaceholder("Banner Preview", Modifier.fillMaxWidth().height(90.dp))
                    }
                    AppButton("Pick Banner Image", icon = Icons.Outlined.AddPhotoAlternate, variant = ButtonVariant.OUTLINE, onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    })
                    AppTextField(title, { title = it }, "Banner Headline")
                    AppTextField(subtitle, { subtitle = it }, "Subtitle / Offer")
                    AppTextField(collection, { collection = it }, "Target Collection")
                }
            },
            confirmButton = {
                AppButton("Save Banner", enabled = title.isNotBlank(), onClick = {
                    val now = System.currentTimeMillis()
                    onUpsertBanner(
                        PromoBanner(
                            id = "BNR-$now",
                            title = title.trim(),
                            subtitle = subtitle.trim().ifBlank { "New Vastraline Drop" },
                            targetCollection = collection.trim(),
                            customImageUri = imageUri,
                            startDateMillis = now,
                            endDateMillis = now + 14L * 86_400_000L,
                            active = true,
                        ),
                    )
                    showCreate = false
                })
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun LookbookScreen(posts: List<LookbookPost>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("lookbook_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Blog & Lookbook", style = MaterialTheme.typography.headlineMedium)
            Text("Editorial style stories linked to shirt collections", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(posts, key = { it.id }) { post ->
            SectionCard {
                if (post.imageRes != null) {
                    Image(
                        painter = painterResource(id = post.imageRes),
                        contentDescription = post.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(140.dp).clip(MaterialTheme.shapes.small),
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(post.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    StatusBadge(if (post.published) "Published" else "Draft", if (post.published) BadgeTone.SUCCESS else BadgeTone.NEUTRAL)
                }
                Spacer(Modifier.height(4.dp))
                Text(post.styleNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text("Featured: ${post.featuredProducts.joinToString()} • ${Formatters.formatDate(post.publishedDateMillis)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
