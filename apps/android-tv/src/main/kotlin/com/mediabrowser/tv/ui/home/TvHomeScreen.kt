package com.mediabrowser.tv.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import com.mediabrowser.core.browser.UrlNormalizer
import com.mediabrowser.core.data.BookmarkTile
import com.mediabrowser.core.data.HistoryEntry
import com.mediabrowser.core.theme.MediaColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvHomeScreen(
    bookmarks: List<BookmarkTile>,
    history: List<HistoryEntry>,
    vpnConnected: Boolean,
    connectedRemotes: Int,
    onOpenUrl: (String) -> Unit,
    onAddBookmark: (String) -> Unit,
    onOpenPairing: () -> Unit
) {
    var addressInput by remember { mutableStateOf("") }
    var addressBarFocused by remember { mutableStateOf(false) }

    val submitAddress = {
        if (addressInput.isNotBlank()) {
            val targetUrl = UrlNormalizer.normalize(addressInput)
            addressInput = ""
            onOpenUrl(targetUrl)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF15192B),
                        MediaColors.BgOled
                    ),
                    radius = 1100f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 28.dp)
        ) {
            // 1. Top Status & Brand Bar (VYPN-inspiriert: clean, minimalistisch, Status-Pills)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(MediaColors.Primary, MediaColors.FocusRing)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "MediaBrowser",
                            color = MediaColors.TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = if (connectedRemotes > 0) {
                                "Handy-Remote verbunden"
                            } else {
                                "Ad- & Popup-Schutz aktiv"
                            },
                            color = MediaColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Status-Pill: VPN
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(MediaColors.Surface.copy(alpha = 0.85f))
                            .border(1.dp, MediaColors.BorderSubtle, RoundedCornerShape(999.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (vpnConnected) MediaColors.StatusConnected else MediaColors.TextSecondary
                                )
                        )
                        Text(
                            text = if (vpnConnected) "VPN Geschützt" else "VPN Bereit",
                            color = MediaColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Action-Pill: Handy koppeln
                    Surface(
                        onClick = onOpenPairing,
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(999.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = MediaColors.SurfaceElevated,
                            focusedContainerColor = MediaColors.Primary
                        ),
                        border = ClickableSurfaceDefaults.border(
                            focusedBorder = Border(BorderStroke(2.dp, MediaColors.FocusRing))
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (connectedRemotes > 0) "Remote ($connectedRemotes)" else "Handy koppeln",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // 2. Hero-Adress- & Suchleiste mit automatischem https://-Präfix
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MediaColors.SurfaceElevated.copy(alpha = 0.92f))
                    .border(
                        width = if (addressBarFocused) 2.dp else 1.dp,
                        color = if (addressBarFocused) MediaColors.FocusRing else MediaColors.BorderSubtle,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = MediaColors.StatusConnected,
                    modifier = Modifier.size(18.dp)
                )

                // Sichtbares https://-Prefix-Badge (Nutzer tippt nur z. B. "google.de")
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MediaColors.Surface)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "https://",
                        color = MediaColors.FocusRing,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (addressInput.isEmpty()) {
                        Text(
                            text = "Webseite eingeben (z. B. google.de, huhu.to) oder suchen...",
                            color = MediaColors.TextSecondary,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = addressInput,
                        onValueChange = { addressInput = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MediaColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(MediaColors.FocusRing),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(onGo = { submitAddress() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { addressBarFocused = it.isFocused }
                    )
                }

                // Schnell als Favorit speichern
                Surface(
                    onClick = {
                        if (addressInput.isNotBlank()) {
                            onAddBookmark(addressInput)
                        }
                    },
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = MediaColors.Surface,
                        focusedContainerColor = MediaColors.SurfaceElevated
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(2.dp, MediaColors.FocusRing))
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.StarBorder,
                        contentDescription = "Als Favorit speichern",
                        tint = MediaColors.TextPrimary,
                        modifier = Modifier.padding(10.dp).size(20.dp)
                    )
                }

                // Öffnen-Button
                Surface(
                    onClick = submitAddress,
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = MediaColors.Primary,
                        focusedContainerColor = MediaColors.FocusRing
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(2.dp, Color.White))
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Öffnen",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // 3. Zuletzt besucht (falls Verlauf vorhanden)
            if (history.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = "Zuletzt besucht",
                    color = MediaColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(history.take(8), key = { it.url }) { entry ->
                        Surface(
                            onClick = { onOpenUrl(entry.url) },
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = MediaColors.Surface.copy(alpha = 0.9f),
                                focusedContainerColor = MediaColors.SurfaceElevated
                            ),
                            border = ClickableSurfaceDefaults.border(
                                border = Border(BorderStroke(1.dp, MediaColors.BorderSubtle)),
                                focusedBorder = Border(BorderStroke(2.dp, MediaColors.FocusRing))
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = MediaColors.FocusRing,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = entry.title,
                                    color = MediaColors.TextPrimary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 4. Favoriten-Kacheln (modernes Karten-Grid mit Scale-Animation & Glow)
            Text(
                text = "Schnellzugriff & Favoriten",
                color = MediaColors.TextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(14.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(bookmarks, key = { it.id }) { tile ->
                    BookmarkCard(tile = tile, onClick = { onOpenUrl(tile.url) })
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun BookmarkCard(
    tile: BookmarkTile,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(targetValue = if (focused) 1.04f else 1f, label = "cardScale")
    val accentColor = Color(tile.accentHex)

    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(18.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MediaColors.SurfaceElevated.copy(alpha = 0.85f),
            focusedContainerColor = MediaColors.SurfaceElevated
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, MediaColors.BorderSubtle)),
            focusedBorder = Border(BorderStroke(2.5.dp, MediaColors.FocusRing))
        ),
        modifier = Modifier
            .height(118.dp)
            .scale(scale)
            .onFocusChanged { focused = it.isFocused }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (focused) 0.35f else 0.16f),
                            Color.Transparent
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.9f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tile.title.take(1).uppercase(),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = tile.title,
                        color = MediaColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = UrlNormalizer.displayHost(tile.url),
                    color = if (focused) MediaColors.FocusRing else MediaColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
