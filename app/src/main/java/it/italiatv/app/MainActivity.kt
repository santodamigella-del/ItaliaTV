package it.italiatv.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val Navy = Color(0xFF101827)
private val CardBlue = Color(0xFF1D2A40)
private val Cyan = Color(0xFF42C7F5)
private val Muted = Color(0xFFB8C5D6)

private enum class Tab { CHANNELS, FAVORITES, SOURCES, LINKS }

private data class OfficialLink(val name: String, val description: String, val url: String)

private val officialLinks = listOf(
    OfficialLink("RaiPlay", "Dirette e contenuti Rai", "https://www.raiplay.it/dirette"),
    OfficialLink("Rai News 24", "Informazione in diretta Rai", "https://www.raiplay.it/dirette/rainews24"),
    OfficialLink("Mediaset Infinity", "Dirette e programmi Mediaset", "https://www.mediasetinfinity.mediaset.it/"),
    OfficialLink("La7", "Diretta e programmi La7", "https://www.la7.it/dirette-tv"),
    OfficialLink("Pluto TV", "Canali e on demand gratuiti", "https://pluto.tv/it/live-tv"),
    OfficialLink("Rai Cultura", "Storia, arte, scienza e cultura", "https://www.raicultura.it/")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ItaliaTvTheme { ItaliaTvApp() } }
    }
}

@Composable
private fun ItaliaTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan, onPrimary = Navy,
            background = Navy, surface = CardBlue, onSurface = Color.White
        ),
        content = content
    )
}

@Composable
private fun ItaliaTvApp() {
    val context = LocalContext.current
    val repo = remember { Repository(context) }
    val scope = rememberCoroutineScope()

    val providers = remember { mutableStateListOf<Provider>().apply { addAll(repo.loadProviders()) } }
    var current by remember {
        mutableStateOf(providers.firstOrNull { it.url == repo.lastProviderUrl() } ?: providers.first())
    }
    var channels by remember { mutableStateOf(emptyList<Channel>()) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var forceRefresh by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }

    val favorites = remember { mutableStateListOf<String>().apply { addAll(repo.loadFavorites()) } }
    var tab by remember { mutableStateOf(Tab.CHANNELS) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var epgGuide by remember { mutableStateOf(EpgGuide(emptyMap())) }

    var playing by remember { mutableStateOf<Channel?>(null) }
    var playingList by remember { mutableStateOf(emptyList<Channel>()) }

    fun toggleFavorite(url: String) {
        if (url in favorites) favorites.remove(url) else favorites.add(url)
        repo.saveFavorites(favorites.toSet())
    }

    LaunchedEffect(current.url, reloadKey) {
        loading = true
        loadError = null
        val result = repo.loadChannels(current, forceRefresh)
        forceRefresh = false
        result.onSuccess { list ->
            channels = list
            val groups = list.map { it.group }.distinct()
            if (selectedGroup == null || selectedGroup !in groups) {
                // Come Hypnotix: raggruppa per paese; partiamo dall'Italia
                selectedGroup = groups.firstOrNull { it.contains("ital", ignoreCase = true) }
            }
        }.onFailure {
            channels = emptyList()
            loadError = "Impossibile caricare la playlist (${it.message ?: "errore di rete"})"
        }
        loading = false
        epgGuide = repo.loadEpg(current.epgUrl)
    }

    val groups = remember(channels) {
        channels.map { it.group }.distinct()
            .sortedWith(compareBy({ !it.contains("ital", ignoreCase = true) }, { it.lowercase() }))
    }

    val visible = when (tab) {
        Tab.FAVORITES -> channels.filter { it.url in favorites }
        else -> channels.filter { selectedGroup == null || it.group == selectedGroup }
    }.filter { search.isBlank() || it.name.contains(search, ignoreCase = true) }

    fun play(channel: Channel, list: List<Channel>) {
        playingList = list
        playing = channel
    }

    BackHandler(enabled = playing != null) { playing = null }

    val current0 = playing
    if (current0 != null) {
        val idx = playingList.indexOf(current0)
        PlayerScreen(
            channel = current0,
            isFavorite = current0.url in favorites,
            onClose = { playing = null },
            onPrev = {
                if (playingList.isNotEmpty()) {
                    playing = playingList[(idx - 1 + playingList.size) % playingList.size]
                }
            },
            onNext = {
                if (playingList.isNotEmpty()) {
                    playing = playingList[(idx + 1) % playingList.size]
                }
            },
            onFavorite = { toggleFavorite(current0.url) }
        )
        return
    }

    Scaffold(
        containerColor = Navy,
        bottomBar = {
            NavigationBar(containerColor = CardBlue) {
                NavigationBarItem(tab == Tab.CHANNELS, { tab = Tab.CHANNELS },
                    { Icon(Icons.Default.Tv, null) }, label = { Text("Canali") })
                NavigationBarItem(tab == Tab.FAVORITES, { tab = Tab.FAVORITES },
                    { Icon(Icons.Default.Favorite, null) }, label = { Text("Preferiti") })
                NavigationBarItem(tab == Tab.SOURCES, { tab = Tab.SOURCES },
                    { Icon(Icons.Default.Settings, null) }, label = { Text("Fonti") })
                NavigationBarItem(tab == Tab.LINKS, { tab = Tab.LINKS },
                    { Icon(Icons.Default.Public, null) }, label = { Text("Siti") })
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(14.dp), color = CardBlue) {
                    Icon(Icons.Default.Tv, null, tint = Cyan, modifier = Modifier.padding(10.dp).size(26.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("ITALIA TV", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text(current.name, color = Muted, fontSize = 12.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
                if (tab == Tab.CHANNELS) {
                    IconButton(onClick = { forceRefresh = true; reloadKey++ }) {
                        Icon(Icons.Default.Refresh, "Aggiorna", tint = Cyan)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            when (tab) {
                Tab.CHANNELS, Tab.FAVORITES -> {
                    OutlinedTextField(
                        value = search, onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Cerca canali") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true, shape = RoundedCornerShape(14.dp)
                    )
                    if (tab == Tab.CHANNELS && groups.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(selectedGroup == null, { selectedGroup = null },
                                    label = { Text("Tutti") })
                            }
                            items(groups) { g ->
                                FilterChip(selectedGroup == g, { selectedGroup = g },
                                    label = { Text(g) })
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    when {
                        loading -> Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        loadError != null -> Column {
                            Text(loadError!!, color = Color(0xFFFF8A80))
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { forceRefresh = true; reloadKey++ }) { Text("Riprova") }
                        }
                        visible.isEmpty() -> Text(
                            if (tab == Tab.FAVORITES) "Nessun preferito: tocca il cuore su un canale."
                            else "Nessun canale trovato.", color = Muted
                        )
                        else -> LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(visible) { ch ->
                                ChannelRow(
                                    channel = ch,
                                    favorite = ch.url in favorites,
                                    epgGuide = epgGuide,
                                    onClick = { play(ch, visible) },
                                    onFavorite = { toggleFavorite(ch.url) }
                                )
                            }
                        }
                    }
                }

                Tab.SOURCES -> SourcesTab(
                    providers = providers,
                    current = current,
                    onSelect = {
                        current = it
                        repo.saveLastProvider(it.url)
                        selectedGroup = null
                    },
                    onAdd = { p ->
                        providers.add(p)
                        repo.saveProviders(providers.toList())
                    },
                    onDelete = { p ->
                        providers.remove(p)
                        if (providers.isEmpty()) providers.add(DefaultProvider)
                        repo.saveProviders(providers.toList())
                        if (current == p) {
                            current = providers.first()
                            repo.saveLastProvider(current.url)
                            selectedGroup = null
                        }
                    },
                    onReset = {
                        providers.clear()
                        providers.add(DefaultProvider)
                        repo.saveProviders(providers.toList())
                        current = DefaultProvider
                        repo.saveLastProvider(current.url)
                        selectedGroup = null
                    }
                )

                Tab.LINKS -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item {
                        Text("SITI UFFICIALI", color = Cyan, fontWeight = FontWeight.Bold)
                    }
                    items(officialLinks) { l ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(l.url)))
                            },
                            colors = CardDefaults.cardColors(containerColor = CardBlue),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Text(l.name, fontWeight = FontWeight.Bold)
                                Text(l.description, color = Muted, fontSize = 12.sp)
                            }
                        }
                    }
                    item {
                        Text(
                            "Italia TV non ospita né ritrasmette flussi: riproduce gli indirizzi presenti nelle playlist M3U configurate in «Fonti». Disponibilità e diritti dipendono dai rispettivi editori.",
                            color = Muted, fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    favorite: Boolean,
    epgGuide: EpgGuide,
    onClick: () -> Unit,
    onFavorite: () -> Unit
) {
    val fallback = rememberVectorPainter(Icons.Default.LiveTv)
    val nowEvent = remember(channel.tvgId, epgGuide) {
        val now = System.currentTimeMillis()
        epgGuide.programmes[channel.tvgId]
            ?.firstOrNull { now in it.start..it.stop }
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = CardBlue),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = Color(0xFF29415F), shape = RoundedCornerShape(12.dp)) {
                AsyncImage(
                    model = channel.logo,
                    contentDescription = null,
                    placeholder = fallback,
                    error = fallback,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(48.dp).padding(6.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(channel.name, fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(channel.group.uppercase(), color = Cyan, fontSize = 10.sp, maxLines = 1)
                if (nowEvent != null) {
                    Text(
                        "Ora: ${nowEvent.title}",
                        color = Muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    "Preferito", tint = if (favorite) Color(0xFFFF6B81) else Muted
                )
            }
        }
    }
}

@Composable
private fun SourcesTab(
    providers: List<Provider>,
    current: Provider,
    onSelect: (Provider) -> Unit,
    onAdd: (Provider) -> Unit,
    onDelete: (Provider) -> Unit,
    onReset: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var xtreamName by remember { mutableStateOf("") }
    var xtreamUrl by remember { mutableStateOf("") }
    var xtreamUser by remember { mutableStateOf("") }
    var xtreamPassword by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) { }
            onAdd(Provider("File locale", uri.toString()))
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item { Text("FONTI (PLAYLIST M3U)", color = Cyan, fontWeight = FontWeight.Bold) }
        items(providers) { p ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onSelect(p) },
                colors = CardDefaults.cardColors(containerColor = CardBlue),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = p == current, onClick = { onSelect(p) })
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontWeight = FontWeight.Bold)
                        Text(p.url, color = Muted, fontSize = 11.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { onDelete(p) }) {
                        Icon(Icons.Default.Delete, "Elimina", tint = Muted)
                    }
                }
            }
        }
        item {
            Text("AGGIUNGI FONTE", color = Cyan, fontWeight = FontWeight.Bold)
        }
        item {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
                label = { Text("Nome") }, singleLine = true)
        }
        item {
            OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(),
                label = { Text("URL della playlist M3U") }, singleLine = true)
        }
        item {
            OutlinedTextField(epgUrl, { epgUrl = it }, Modifier.fillMaxWidth(),
                label = { Text("EPG XMLTV (opzionale)") }, singleLine = true)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = url.startsWith("http"),
                    onClick = {
                        onAdd(Provider(name.ifBlank { "Playlist" }, url.trim(), "m3u", epgUrl = epgUrl.trim()))
                        name = ""; url = ""; epgUrl = ""
                    }
                ) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Aggiungi") }
                OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) {
                    Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text("File M3U")
                }
            }
        }
        item { Text("XTREAM CODES", color = Cyan, fontWeight = FontWeight.Bold) }
        item {
            OutlinedTextField(xtreamName, { xtreamName = it }, Modifier.fillMaxWidth(),
                label = { Text("Nome provider") }, singleLine = true)
        }
        item {
            OutlinedTextField(xtreamUrl, { xtreamUrl = it }, Modifier.fillMaxWidth(),
                label = { Text("URL server (http://host:porta)") }, singleLine = true)
        }
        item {
            OutlinedTextField(xtreamUser, { xtreamUser = it }, Modifier.fillMaxWidth(),
                label = { Text("Username") }, singleLine = true)
        }
        item {
            OutlinedTextField(xtreamPassword, { xtreamPassword = it }, Modifier.fillMaxWidth(),
                label = { Text("Password") }, singleLine = true)
        }
        item {
            Button(
                enabled = xtreamUrl.startsWith("http") && xtreamUser.isNotBlank() && xtreamPassword.isNotBlank(),
                onClick = {
                    onAdd(
                        Provider(
                            name = xtreamName.ifBlank { "Xtream" },
                            url = xtreamUrl.trim(),
                            type = "xtream",
                            username = xtreamUser.trim(),
                            password = xtreamPassword
                        )
                    )
                    xtreamName = ""; xtreamUrl = ""; xtreamUser = ""; xtreamPassword = ""
                }
            ) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(6.dp))
                Text("Aggiungi Xtream")
            }
        }
        item {
            TextButton(onClick = onReset) { Text("Ripristina fonte predefinita (Free-TV)") }
        }
        item {
            Text(
                "La fonte predefinita è la stessa di Hypnotix: Free-TV, una playlist di canali gratuiti e pubblici raggruppati per paese. Le altre fonti le scegli e le aggiungi tu.",
                color = Muted, fontSize = 11.sp
            )
        }
    }
}
