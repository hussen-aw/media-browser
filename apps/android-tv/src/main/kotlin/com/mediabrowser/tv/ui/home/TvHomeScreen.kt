package com.mediabrowser.tv.ui.home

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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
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

/**
 * Performance-optimierter OLED-Dark Startbildschirm für Fire TV Sticks (ohne GPU-lastige
 * Radial-Gradients oder Scale-Spring-Animationen -> sofortige, flüssige D-Pad-Reaktion).
 */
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MediaColors.BgOled)
            .padding(horizontal = 44.dp, vertical = 26.dp)
    ) {
        // 1. Top Status & Brand Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MediaColors.Primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "MediaBrowser",
                        color = MediaColors.TextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (connectedRemotes > 0) "Handy-Remote verbunden" else "Ad- & Popup-Schutz aktiv",
                        color = MediaColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MediaColors.Surface)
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

        Spacer(modifier = Modifier.height(22.dp))

        // 2. Hero-Adress- & Suchleiste mit automatischem https://
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MediaColors.SurfaceElevated)
                .border(
                    width = if (addressBarFocused) 2.dp else 1.dp,
                    color = if (addressBarFocused) MediaColors.FocusRing else MediaColors.BorderSubtle,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MediaColors.StatusConnected,
                modifier = Modifier.size(17.dp)
            )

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
                        text = "Webseite eingeben (z. B. google.de) oder suchen...",
                        color = MediaColors.TextSecondary,
                        fontSize = 15.sp,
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
                        fontSize = 15.sp,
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

            Surface(
                onClick = {
                    if (addressInput.isNotBlank()) {
                        onAddBookmark(addressInput)
                    }
                },
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = MediaColors.Surface,
                    focusedContainerColor = MediaColors.Primary
                ),
                border = ClickableSurfaceDefaults.border(
                    focusedBorder = Border(BorderStroke(2.dp, MediaColors.FocusRing))
                )
            ) {
                Icon(
                    imageVector = Icons.Default.StarBorder,
                    contentDescription = "Als Favorit speichern",
                    tint = Color.White,
                    modifier = Modifier.padding(9.dp).size(18.dp)
                )
            }

            Surface(
                onClick = submitAddress,
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = MediaColors.Primary,
                    focusedContainerColor = MediaColors.FocusRing
                ),
                border = ClickableSurfaceDefaults.border(
                    focusedBorder = Border(BorderStroke(2.dp, Color.White))
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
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
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // 3. Zuletzt besucht
        if (history.isNotEmpty()) {
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Zuletzt besucht",
                color = MediaColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(history.take(8), key = { it.url }) { entry ->
                    Surface(
                        onClick = { onOpenUrl(entry.url) },
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = MediaColors.Surface,
                            focusedContainerColor = MediaColors.SurfaceElevated
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(1.dp, MediaColors.BorderSubtle)),
                            focusedBorder = Border(BorderStroke(2.dp, MediaColors.FocusRing))
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MediaColors.FocusRing,
                                modifier = Modifier.size(14.dp)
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

        Spacer(modifier = Modifier.height(20.dp))

        // 4. Favoriten-Kacheln (flach & reaktionsschnell ohne Lag)
        Text(
            text = "Schnellzugriff & Favoriten",
            color = MediaColors.TextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(bookmarks, key = { it.id }) { tile ->
                BookmarkCard(tile = tile, onClick = { onOpenUrl(tile.url) })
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
    val accentColor = Color(tile.accentHex)

    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(16.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MediaColors.SurfaceElevated,
            focusedContainerColor = Color(0xFF252736)
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, MediaColors.BorderSubtle)),
            focusedBorder = Border(BorderStroke(2.5.dp, MediaColors.FocusRing))
        ),
        modifier = Modifier.height(110.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tile.title.take(1).uppercase(),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = tile.title,
                    color = MediaColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = UrlNormalizer.displayHost(tile.url),
                color = MediaColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
