package it.italiatv.app

import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.compose.material.icons.automirrored.filled.ArrowBack

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    channel: Channel,
    isFavorite: Boolean,
    onClose: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onFavorite: () -> Unit
) {
    val context = LocalContext.current
    var error by remember(channel.url) { mutableStateOf<String?>(null) }

    val player = remember {
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) ItaliaTV/2.0")
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(context).setDataSourceFactory(http))
            .build()
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                error = "Flusso non disponibile (${e.errorCodeName})"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(channel.url) {
        error = null
        player.setMediaItem(buildMediaItem(channel.url))
        player.prepare()
        player.playWhenReady = true
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    keepScreenOn = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                }
            }
        )

        // Barra superiore: indietro, nome canale, preferito
        Row(
            Modifier.fillMaxWidth().background(Color(0x99000000))
                .statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Indietro", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(channel.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(channel.group, color = Color(0xFFB8C5D6), fontSize = 11.sp, maxLines = 1)
            }
            IconButton(onClick = onPrev) { Icon(Icons.Default.SkipPrevious, "Precedente", tint = Color.White) }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, "Successivo", tint = Color.White) }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    "Preferito", tint = if (isFavorite) Color(0xFFFF6B81) else Color.White
                )
            }
        }

        error?.let { msg ->
            Column(
                Modifier.align(Alignment.Center).background(Color(0xCC000000)).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(msg, color = Color.White)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { error = null; player.prepare(); player.playWhenReady = true }) {
                        Text("Riprova")
                    }
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(channel.url)))
                    }) { Text("Apri fuori dall'app") }
                    OutlinedButton(onClick = onNext) { Text("Prossimo") }
                }
            }
        }
    }
}

private fun buildMediaItem(url: String): MediaItem {
    val lower = url.lowercase()
    val builder = MediaItem.Builder().setUri(url)
    val mime = when {
        ".mpd" in lower -> MimeTypes.APPLICATION_MPD
        listOf(".mp4", ".mkv", ".webm", ".mp3", ".aac").any { it in lower } -> null
        else -> MimeTypes.APPLICATION_M3U8 // la maggior parte dei flussi live IPTV è HLS
    }
    if (mime != null) builder.setMimeType(mime)
    return builder.build()
}
