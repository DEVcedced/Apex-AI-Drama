package com.devced.apexaidrama

import android.os.Bundle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import android.content.Intent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Night = Color(0xFF0B1020)
private val Panel = Color(0xFF151D31)
private val Violet = Color(0xFFA78BFA)
private val Gold = Color(0xFFF6C86A)
private val Muted = Color(0xFFAAB4C8)

data class Drama(val id: String, val title: String, val genre: String, val episodes: Int, val description: String, val tag: String, val episodeList: List<DramaEpisode> = emptyList(), val videoUrl: String? = null)
data class DramaEpisode(val id: String, val number: Int, val title: String)

private const val SUPABASE_URL = "https://erexgcvbvchossehranl.supabase.co"
private const val SUPABASE_PUBLISHABLE_KEY = "sb_publishable_UcEBz_Hgbbc4MDbLxmB-NA_0-7Et4iu"


private data class ApexSession(val accessToken: String, val email: String, val userId: String, val refreshToken: String = "")

private fun authApexAccount(email: String, password: String, signUp: Boolean): ApexSession {
    val endpoint = if (signUp) "/auth/v1/signup" else "/auth/v1/token?grant_type=password"
    val connection = (URL("$SUPABASE_URL$endpoint").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 20000
        doOutput = true
        setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
    }
    try {
        connection.outputStream.use {
            it.write(JSONObject().put("email", email.trim()).put("password", password).toString().toByteArray(Charsets.UTF_8))
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        if (code !in 200..299) {
            val message = if (code == 429 || json.optString("code") == "over_email_send_rate_limit") {
                "Too many confirmation emails were requested. Wait before trying again. The app owner must configure custom SMTP in Supabase for reliable sign-ups."
            } else json.optString("msg").ifBlank { json.optString("message").ifBlank { json.optString("error_description").ifBlank { json.optString("error").ifBlank { "Authentication failed ($code)." } } } }
            error(message)
        }
        val token = json.optString("access_token")
        if (token.isBlank()) error("Account created. Verify your email, then sign in to continue.")
        val user = json.optJSONObject("user") ?: error("Authentication response did not include an account.")
        val userId = user.optString("id")
        if (userId.isBlank()) error("Authentication response did not include your account ID.")
        return ApexSession(token, user.optString("email").ifBlank { email.trim() }, userId, json.optString("refresh_token"))
    } finally { connection.disconnect() }
}

private fun refreshApexSession(refreshToken: String): ApexSession {
    if (refreshToken.isBlank()) error("Your saved session has no refresh token. Please sign in again.")
    val connection = (URL("$SUPABASE_URL/auth/v1/token?grant_type=refresh_token").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 20000
        doOutput = true
        setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
    }
    try {
        connection.outputStream.use {
            it.write(JSONObject().put("refresh_token", refreshToken).toString().toByteArray(Charsets.UTF_8))
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        if (code !in 200..299) {
            val message = json.optString("msg").ifBlank {
                json.optString("message").ifBlank { json.optString("error_description").ifBlank { "Session refresh failed ($code)." } }
            }
            error(message)
        }
        val token = json.optString("access_token")
        val user = json.optJSONObject("user") ?: error("Session refresh did not return account details.")
        val userId = user.optString("id")
        if (token.isBlank() || userId.isBlank()) error("Session refresh returned incomplete account details.")
        return ApexSession(token, user.optString("email"), userId, json.optString("refresh_token").ifBlank { refreshToken })
    } finally {
        connection.disconnect()
    }
}

private fun fetchApexCoinBalance(accessToken: String): Long {
    val connection = (URL("$SUPABASE_URL/rest/v1/apex_coin_wallets?select=balance&limit=1").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 15000
        setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Authorization", "Bearer $accessToken")
        setRequestProperty("Accept", "application/json")
    }
    try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        if (code !in 200..299) error("Could not load your secure coin wallet.")
        val rows = JSONArray(body)
        return if (rows.length() > 0) rows.getJSONObject(0).optLong("balance", 0) else 0L
    } finally { connection.disconnect() }
}

private fun hasApexDailyClaim(accessToken: String): Boolean {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(Date())
    val connection = (URL("$SUPABASE_URL/rest/v1/apex_coin_claims?select=id&reward_key=eq.daily_checkin&reward_date=eq.$date&limit=1").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 12000
        readTimeout = 15000
        setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Authorization", "Bearer $accessToken")
        setRequestProperty("Accept", "application/json")
    }
    try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        if (code !in 200..299) error("Could not verify today's reward status.")
        return JSONArray(body).length() > 0
    } finally { connection.disconnect() }
}

private fun claimApexDailyCoins(accessToken: String): JSONObject {
    val connection = (URL("$SUPABASE_URL/functions/v1/claim-apex-coins").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 20000
        doOutput = true
        setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Authorization", "Bearer $accessToken")
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
    }
    try {
        connection.outputStream.use { it.write(JSONObject().put("reward_key", "daily_checkin").toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        val result = JSONObject(body)
        if (code !in 200..299) error(result.optString("error").ifBlank { "Coin claim failed." })
        return result
    } finally { connection.disconnect() }
}


private fun createTelegramLink(accessToken: String): JSONObject {
    val connection = (URL("$SUPABASE_URL/functions/v1/telegram-account-link").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 20000
        doOutput = true
        setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Authorization", "Bearer $accessToken")
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
    }
    try {
        connection.outputStream.use { it.write("{}".toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        val result = JSONObject(body)
        if (code !in 200..299) error(result.optString("error").ifBlank { "Could not start Telegram linking." })
        return result
    } finally { connection.disconnect() }
}

private fun fetchPublishedDramas(): List<Drama> {
    val url = URL("$SUPABASE_URL/rest/v1/dramas?select=id,title,synopsis,genres,episodes(id,episode_number,title)&status=eq.published&episodes.status=eq.published&order=created_at.desc")
    val connection = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15000
        readTimeout = 15000
        setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Accept", "application/json")
    }
    try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        if (code !in 200..299) throw IllegalStateException("Supabase request failed ($code): $body")
        val rows = JSONArray(body)
        return List(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            val genres = row.optJSONArray("genres")
            val genre = genres?.let { array ->
                (0 until array.length()).mapNotNull { i -> array.optString(i).takeIf { it.isNotBlank() } }.joinToString(" • ")
            }.orEmpty().ifBlank { "Drama" }
            val episodeRows = row.optJSONArray("episodes")
            val episodeList = episodeRows?.let { array ->
                (0 until array.length()).mapNotNull { i ->
                    val item = array.optJSONObject(i) ?: return@mapNotNull null
                    val id = item.optString("id")
                    if (id.isBlank()) null else DramaEpisode(
                        id = id,
                        number = item.optInt("episode_number", 1),
                        title = item.optString("title", "Episode ${item.optInt("episode_number", 1)}")
                    )
                }
            }.orEmpty()
            Drama(
                id = row.optString("id"),
                title = row.optString("title", "Untitled drama"),
                genre = genre,
                episodes = episodeList.size,
                description = row.optString("synopsis", "").ifBlank { "More story details coming soon." },
                tag = "APEX SERIES",
                episodeList = episodeList
            )
        }
    } finally {
        connection.disconnect()
    }
}

private fun requestPlaybackUrl(episodeId: String): String {
    val connection = (URL("$SUPABASE_URL/functions/v1/video-playback").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 20000
        doOutput = true
        setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
    }
    try {
        connection.outputStream.use {
            it.write(JSONObject().put("episode_id", episodeId).toString().toByteArray(Charsets.UTF_8))
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val body = stream.bufferedReader().use { it.readText() }
        if (code !in 200..299) {
            val message = runCatching { JSONObject(body).optString("error") }.getOrDefault("Playback unavailable")
            error(message.ifBlank { "Playback unavailable ($code)" })
        }
        val playbackUrl = JSONObject(body).optString("playback_url")
        check(playbackUrl.startsWith("https://")) { "The server did not return a valid playback URL." }
        return playbackUrl
    } finally {
        connection.disconnect()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(17, 19, 21)
        window.navigationBarColor = android.graphics.Color.rgb(17, 19, 21)
        setContent { ApexApp() }
    }
}

@Composable
fun ApexApp() {
    val context = LocalContext.current
    val watchlistPrefs = remember { context.getSharedPreferences("apex_watchlist", android.content.Context.MODE_PRIVATE) }
    var splash by remember { mutableStateOf(true) }
    var tab by remember { mutableStateOf("Home") }
    var reportIssue by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Drama?>(null) }
    var dramas by remember { mutableStateOf<List<Drama>>(emptyList()) }
    var dramasLoading by remember { mutableStateOf(true) }
    var dramasError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            dramas = withContext(Dispatchers.IO) { fetchPublishedDramas() }
            dramasError = null
        } catch (error: Exception) {
            dramasError = error.message ?: "Unable to load the Apex catalogue."
        } finally {
            dramasLoading = false
        }
    }
    var query by remember { mutableStateOf("") }
    var saved by remember {
        mutableStateOf(watchlistPrefs.getStringSet("saved_titles", emptySet())?.toSet() ?: emptySet())
    }
    val rewardPrefs = remember { context.getSharedPreferences("apex_rewards", android.content.Context.MODE_PRIVATE) }
    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var exploredToday by remember {
        mutableStateOf(rewardPrefs.getString("explored_date", "") == todayKey)
    }
    LaunchedEffect(selected?.title) {
        if (selected != null && !exploredToday) {
            exploredToday = true
            rewardPrefs.edit().putString("explored_date", todayKey).apply()
        }
    }
    fun toggleSaved(title: String) {
        val updated = if (saved.contains(title)) saved - title else saved + title
        saved = updated
        watchlistPrefs.edit().putStringSet("saved_titles", updated).apply()
    }
    LaunchedEffect(Unit) { delay(1700); splash = false }

    MaterialTheme(colorScheme = darkColorScheme(background = Night, surface = Panel, primary = Violet, onBackground = Color.White, onSurface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            when {
                splash -> PremiumSplash()
                reportIssue -> ReportIssueScreen(onBack = { reportIssue = false })
                selected != null -> DramaDetails(selected!!, saved.contains(selected!!.title),
                    { toggleSaved(selected!!.title) },
                    { selected = null })
                else -> Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        when (tab) {
                            "Search" -> SearchScreen(dramas, query, { query = it }) { selected = it }
                            "Watchlist" -> WatchlistScreen(dramas.filter { saved.contains(it.title) }) { selected = it }
                            "Profile" -> ProfileScreen(saved.size, exploredToday, onOpenReportIssue = { reportIssue = true })
                            else -> HomeScreen(dramas = dramas, loading = dramasLoading, error = dramasError, saved = saved, onToggleSave = { title -> toggleSaved(title) }) { selected = it }
                        }
                    }
                    NavigationBar(containerColor = Panel, tonalElevation = 0.dp) {
                        val tabs = listOf("Home", "Search", "Watchlist", "Profile")
                        val icons = listOf(Icons.Default.Home, Icons.Default.Search, Icons.Default.Bookmark, Icons.Default.Person)
                        tabs.forEachIndexed { i, item ->
                            NavigationBarItem(selected = tab == item, onClick = { tab = item },
                                icon = { Icon(icons[i], contentDescription = item) }, label = { Text(item, fontSize = 10.sp) },
                                colors = NavigationBarItemDefaults.colors(selectedIconColor = Violet, selectedTextColor = Color.White,
                                    unselectedIconColor = Muted, unselectedTextColor = Muted, indicatorColor = Violet.copy(alpha = .16f)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ApexMark(size: androidx.compose.ui.unit.Dp = 54.dp) {
    Image(
        painter = painterResource(id = R.drawable.ic_apex_logo),
        contentDescription = "Apex AI Drama premium logo",
        contentScale = ContentScale.Fit,
        modifier = Modifier.size(size)
    )
}

@Composable
fun PremiumSplash() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Image(
            painter = painterResource(id = R.drawable.apex_splash),
            contentDescription = "Apex AI Drama premium splash screen",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun BrandHeader(subtitle: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        ApexMark(42.dp)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text("APEX", fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Text(subtitle.uppercase(), color = Muted, fontSize = 9.sp, letterSpacing = 1.8.sp)
        }
        Text("PREMIUM", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp,
            modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Gold.copy(alpha = .12f)).padding(horizontal = 10.dp, vertical = 7.dp))
    }
}

@Composable
fun HomeScreen(dramas: List<Drama>, loading: Boolean, error: String?, saved: Set<String>, onToggleSave: (String) -> Unit, onSelect: (Drama) -> Unit) {
    if (dramas.isEmpty()) {
        CatalogueEmptyState(loading, error)
        return
    }
    val pagerState = rememberPagerState(pageCount = { dramas.size })
    VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize(), pageSpacing = 0.dp) { page ->
        TikTokDramaPage(
            drama = dramas[page],
            index = page,
            isSaved = saved.contains(dramas[page].title),
            onToggleSave = { onToggleSave(dramas[page].title) },
            onSelect = { onSelect(dramas[page]) }
        )
    }
}

@Composable
fun TikTokDramaPage(
    drama: Drama,
    index: Int,
    isSaved: Boolean,
    onToggleSave: () -> Unit,
    onSelect: () -> Unit
) {
    val context = LocalContext.current
    var liked by remember(drama.title) { mutableStateOf(false) }
    Box(
        Modifier.fillMaxSize().background(            Brush.linearGradient(listOf(Color(0xFF263B67), Color(0xFF0B1020), Color(0xFF182B49), Color(0xFF111B30)))
        )
    ) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(.72f)
            .background(Brush.verticalGradient(listOf(Color(0xFF8B7955).copy(alpha = .30f), Color.Transparent, Night))))
        Column(Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 18.dp)) {
            Text("APEX", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
            Text("DRAMA FEED", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        }
        Text("FOR YOU     |     FOLLOWING", color = Color.White.copy(alpha = .82f), fontSize = 10.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 25.dp))
        Column(Modifier.align(Alignment.Center).padding(horizontal = 46.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(190.dp).clip(RoundedCornerShape(30.dp))) {
                PosterTile(drama, Modifier.fillMaxSize())
            }
            Text(if (drama.videoUrl == null) "ARTWORK PREVIEW • TRAILER COMING SOON" else "OFFICIAL VIDEO",
                color = Gold, fontSize = 8.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp, modifier = Modifier.padding(top = 13.dp))
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(.78f).padding(start = 18.dp, end = 8.dp, bottom = 24.dp)) {
            Text("@apexdrama_official", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(drama.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 7.dp))
            Text(drama.genre + "  •  " + drama.episodes + " episodes", color = Color.White.copy(alpha = .78f),
                fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            Text(drama.description, color = Color.White.copy(alpha = .86f), fontSize = 11.sp, lineHeight = 16.sp,
                maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
            Text("TAP TO VIEW SERIES  ›", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp, modifier = Modifier.clickable { onSelect() }.padding(top = 13.dp))
        }
        Column(Modifier.align(Alignment.BottomEnd).padding(end = 13.dp, bottom = 35.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(19.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Panel.copy(alpha = .88f)).clickable {
                    liked = !liked
                }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Favorite, contentDescription = "Like",
                        tint = if (liked) Color(0xFFFF6B8A) else Color.White, modifier = Modifier.size(25.dp))
                }
                Text(if (liked) "Liked" else "Like", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Panel.copy(alpha = .88f)).clickable { onSelect() },
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = "Open drama details", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Text("Details", color = Color.White, fontSize = 10.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Panel.copy(alpha = .88f)).clickable { onToggleSave() },
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Bookmark, contentDescription = "Save",
                        tint = if (isSaved) Gold else Color.White, modifier = Modifier.size(24.dp))
                }
                Text(if (isSaved) "Saved" else "Save", color = Color.White, fontSize = 10.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Panel.copy(alpha = .88f)).clickable {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Watch " + drama.title + " on Apex AI Drama.")
                    }
                    context.startActivity(Intent.createChooser(send, "Share drama"))
                }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Share, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(23.dp))
                }
                Text("Share", color = Color.White, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun FeaturedCard(drama: Drama, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF263B67), Color(0xFF26304F), Color(0xFF172B3D), Panel)))
        .clickable { onClick() }.padding(20.dp)) {
        Text("✦  ${drama.tag}     •     APEX ORIGINAL", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.height(42.dp))
        Text(drama.title, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(drama.genre, color = Color(0xFFD7E2F5), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
        Text(drama.description, color = Color.White.copy(alpha = .75f), fontSize = 12.sp, lineHeight = 18.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 12.dp))
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("EXPLORE SERIES  →", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(30.dp)).background(Violet).padding(horizontal = 16.dp, vertical = 11.dp))
            Spacer(Modifier.weight(1f))
            Text("${drama.episodes} EPISODES", color = Color.White.copy(alpha = .65f), fontSize = 9.sp)
        }
    }
}

@Composable
fun TrendingCard(rank: Int, drama: Drama, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)
        .clip(RoundedCornerShape(17.dp)).background(Panel).clickable { onClick() }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(rank.toString().padStart(2, '0'), color = Violet, fontSize = 21.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(34.dp))
        PosterTile(drama, Modifier.size(62.dp, 76.dp))
        Column(Modifier.padding(start = 13.dp).weight(1f)) {
            Text(drama.title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(drama.genre, color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
            Text(drama.tag, color = Gold, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(top = 7.dp))
        }
        Text("›", color = Muted, fontSize = 27.sp)
    }
}

@Composable
fun PosterTile(drama: Drama, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF263B67), Color(0xFF4A2F68), Color(0xFF14505A))))
    ) {
        val hero = maxWidth > 120.dp
        Box(
            Modifier.fillMaxWidth(.82f).aspectRatio(1f).align(Alignment.TopEnd)
                .offset(x = maxWidth * .19f, y = -maxWidth * .10f)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0x9959D9FF), Color(0x553C48C9), Color.Transparent)))
        )
        Box(
            Modifier.fillMaxWidth(1f).height(2.dp).align(Alignment.Center)
                .rotate(-42f)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, Gold.copy(alpha = .7f), Violet.copy(alpha = .5f), Color.Transparent)))
        )
        Box(
            Modifier.fillMaxWidth(.68f).height(1.dp).align(Alignment.Center)
                .rotate(42f)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .28f), Color.Transparent)))
        )
        if (hero) {
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE0B1020)))
                ).padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("APEX ORIGINAL  •  ${drama.tag}", color = Gold, fontSize = 8.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1)
                Text(drama.title, color = Color.White, fontSize = 17.sp,
                    fontWeight = FontWeight.Black, lineHeight = 19.sp, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
                Text(drama.genre.uppercase(), color = Color.White.copy(alpha = .72f),
                    fontSize = 7.sp, letterSpacing = 1.sp, maxLines = 1)
            }
        } else {
            Text(drama.title.take(1), color = Color.White.copy(alpha = .96f),
                fontSize = 29.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.Center))
            Box(Modifier.align(Alignment.BottomEnd).padding(6.dp).size(6.dp)
                .clip(CircleShape).background(Gold))
        }
    }
}

@Composable
fun SearchScreen(dramas: List<Drama>, query: String, onQuery: (String) -> Unit, onSelect: (Drama) -> Unit) {
    Column(Modifier.fillMaxSize().background(Night)) {
        BrandHeader("Curated for your next obsession")
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Discover", fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-.6).sp)
            Text("Stories worth staying up for.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(17.dp))
            OutlinedTextField(
                value = query, onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search dramas, titles or genres", color = Muted) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = Violet) },
                singleLine = true, shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Violet, unfocusedBorderColor = Color(0xFF33415D),
                    focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    cursorColor = Gold
                )
            )
            Spacer(Modifier.height(17.dp))
            Text(if (query.isBlank()) "HANDPICKED FOR YOU" else "SEARCH RESULTS",
                color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.7.sp)
            Text(if (query.isBlank()) "Explore the collection" else "Matches for “$query”",
                fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp, bottom = 8.dp))
        }
        val results = dramas.filter { it.title.contains(query, true) || it.genre.contains(query, true) || it.description.contains(query, true) }
        if (results.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Violet, modifier = Modifier.size(38.dp))
                Text("No stories found", fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Text("Try another title or genre.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
            }
        } else DramaList(results, onSelect)
    }
}

@Composable
fun CatalogueEmptyState(loading: Boolean, error: String?) {
    Column(Modifier.fillMaxSize().background(Night).padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        ApexMark(66.dp)
        Text(if (loading) "Loading Apex catalogue" else if (error != null) "Catalogue unavailable" else "No published dramas yet", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp))
        Text(if (loading) "Connecting to the Apex library..." else if (error != null) error else "New series will appear here after an admin reviews and publishes them.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun WatchlistScreen(list: List<Drama>, onSelect: (Drama) -> Unit) {
    Column(Modifier.fillMaxSize().background(Night)) {
        BrandHeader("Your personal premiere shelf")
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("My watchlist", fontSize = 29.sp, fontWeight = FontWeight.Black)
            Text("${list.size} saved ${if (list.size == 1) "series" else "series"}",
                color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
        }
        if (list.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 46.dp)
                .clip(RoundedCornerShape(26.dp)).background(Panel).padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Bookmark, contentDescription = null, tint = Gold, modifier = Modifier.size(42.dp))
                Text("Your next favorite starts here", fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 14.dp))
                Text("Save a drama from the feed and it will be waiting here whenever you are ready.",
                    color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp))
            }
        } else DramaList(list, onSelect)
    }
}

@Composable
fun DramaList(list: List<Drama>, onSelect: (Drama) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
        itemsIndexed(list) { index, drama -> TrendingCard(index + 1, drama) { onSelect(drama) } }
    }
}

@Composable
fun ApexVideoPlayer(videoUrl: String) {
    val context = LocalContext.current
    val player = remember(videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoUrl))
            prepare()
            playWhenReady = false
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(24.dp)),
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                this.player = player
                useController = true
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
        },
        update = { it.player = player }
    )
}

@Composable
fun DramaDetails(drama: Drama, isSaved: Boolean, onSave: () -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var activeVideoUrl by remember(drama.id) { mutableStateOf<String?>(null) }
    var loadingEpisode by remember { mutableStateOf<String?>(null) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(Night)) {
        Row(
            Modifier.fillMaxWidth().background(Night).clickable { onBack() }.padding(horizontal = 20.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("‹", color = Gold, fontSize = 27.sp, fontWeight = FontWeight.Light)
            Text("  BACK TO APEX", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Spacer(Modifier.weight(1f))
            ApexMark(30.dp)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(330.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF263B67), Color(0xFF17233A), Color(0xFF080D19))))) {
                if (activeVideoUrl != null) ApexVideoPlayer(activeVideoUrl!!)
                else {
                    Box(Modifier.fillMaxSize().background(Brush.radialGradient(
                        listOf(Color(0x996B5CE7), Color(0x4440B8A8), Color.Transparent)
                    )), contentAlignment = Alignment.Center) {
                        PosterTile(drama, Modifier.fillMaxSize())
                        Box(Modifier.align(Alignment.Center).size(76.dp).clip(CircleShape)
                            .background(Color(0xDD0B1020)).border(1.dp, Gold.copy(alpha = .7f), CircleShape),
                            contentAlignment = Alignment.Center) {
                            Text("▶", color = Gold, fontSize = 27.sp)
                        }
                    }
                }
                Text("APEX ORIGINAL", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Black,
                    letterSpacing = 1.8.sp, modifier = Modifier.align(Alignment.TopStart).padding(16.dp)
                        .clip(RoundedCornerShape(30.dp)).background(Color(0xDD0B1020)).padding(horizontal = 11.dp, vertical = 7.dp))
            }
            Column(Modifier.padding(horizontal = 21.dp, vertical = 21.dp)) {
                Text(drama.tag, color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                Text(drama.title, fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(top = 7.dp))
                Text("${drama.genre}   •   ${drama.episodes} episodes   •   HD",
                    color = Violet, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 9.dp))
                Spacer(Modifier.height(17.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Apex Pick", "Full story", "Premium feel").forEach { label ->
                        Text(label, color = Color(0xFFEAF0FF), fontSize = 9.sp,
                            modifier = Modifier.clip(RoundedCornerShape(30.dp)).background(Panel)
                                .padding(horizontal = 11.dp, vertical = 8.dp))
                    }
                }
                Text("ABOUT THIS SERIES", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp, modifier = Modifier.padding(top = 24.dp))
                Text(drama.description, color = Color(0xFFB5C2D8), fontSize = 13.sp, lineHeight = 21.sp,
                    modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(22.dp))
                Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (isSaved) Panel else Violet,
                        contentColor = Color.White)) {
                    Icon(Icons.Default.Bookmark, contentDescription = null)
                    Spacer(Modifier.width(9.dp))
                    Text(if (isSaved) "SAVED TO YOUR WATCHLIST" else "ADD TO WATCHLIST",
                        fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = .5.sp)
                }
                Spacer(Modifier.height(22.dp))
                Text("AVAILABLE EPISODES", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                if (drama.episodeList.isEmpty()) {
                    Text("Episodes will appear here after an admin reviews and publishes the video.",
                        color = Muted, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 9.dp))
                } else {
                    drama.episodeList.forEach { episode ->
                        Row(
                            Modifier.fillMaxWidth().padding(top = 9.dp).clip(RoundedCornerShape(15.dp))
                                .background(Panel).padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("EPISODE ${episode.number}", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(episode.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 4.dp))
                            }
                            Button(
                                onClick = {
                                    loadingEpisode = episode.id
                                    playbackError = null
                                    activeVideoUrl = null
                                    scope.launch {
                                        try {
                                            activeVideoUrl = withContext(Dispatchers.IO) { requestPlaybackUrl(episode.id) }
                                        } catch (error: Exception) {
                                            playbackError = error.message ?: "Could not authorize playback."
                                        } finally {
                                            loadingEpisode = null
                                        }
                                    }
                                },
                                enabled = loadingEpisode == null,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Violet, disabledContainerColor = Color(0xFF343044)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (loadingEpisode == episode.id) CircularProgressIndicator(Modifier.size(15.dp), color = Color.White, strokeWidth = 2.dp)
                                else Text("PLAY", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                playbackError?.let {
                    Text(it, color = Color(0xFFFF9292), fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}


@Composable
fun ProfileScreen(savedCount: Int, hasExploredDrama: Boolean, onOpenReportIssue: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("apex_auth", android.content.Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf(prefs.getString("access_token", null)?.let { token -> prefs.getString("user_id", null)?.let { uid -> ApexSession(token, prefs.getString("email", "") ?: "", uid, prefs.getString("refresh_token", "") ?: "") } }) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSignUp by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var coins by remember { mutableStateOf(0L) }
    var checkedIn by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var telegramLinkBusy by remember { mutableStateOf(false) }
    var telegramLinked by remember { mutableStateOf(false) }
    var telegramLinkUrl by remember { mutableStateOf<String?>(null) }
    var telegramStatus by remember { mutableStateOf<String?>(null) }

    fun refreshWallet(active: ApexSession) {
        scope.launch {
            busy = true
            errorText = null
            try {
                val values = withContext(Dispatchers.IO) {
                    Pair(fetchApexCoinBalance(active.accessToken), hasApexDailyClaim(active.accessToken))
                }
                coins = values.first
                checkedIn = values.second
            } catch (e: Exception) {
                errorText = e.message ?: "Could not load your coin wallet."
            } finally { busy = false }
        }
    }

    LaunchedEffect(Unit) {
        val savedSession = session ?: return@LaunchedEffect
        try {
            val renewed = withContext(Dispatchers.IO) { refreshApexSession(savedSession.refreshToken) }
            session = renewed
            prefs.edit()
                .putString("access_token", renewed.accessToken)
                .putString("refresh_token", renewed.refreshToken)
                .putString("email", renewed.email)
                .putString("user_id", renewed.userId)
                .apply()
            refreshWallet(renewed)
        } catch (e: Exception) {
            errorText = "Session renewal failed. Check your connection and retry. " + (e.message ?: "")
            refreshWallet(savedSession)
        }
    }

    Column(Modifier.fillMaxSize()) {
        BrandHeader("Your Apex account")
        if (session == null) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(28.dp))
                ApexMark(74.dp)
                Text(if (isSignUp) "Create your Apex account" else "Sign in to Apex", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 15.dp))
                Text("Sign in or create an account to claim and keep your coins securely.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp))
                Spacer(Modifier.height(24.dp))
                OutlinedTextField(value = email, onValueChange = { email = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = password, onValueChange = { password = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Password") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (email.isBlank() || password.length < 6) { errorText = "Enter a valid email and a password with at least 6 characters." }
                        else {
                            busy = true; errorText = null
                            scope.launch {
                                try {
                                    val newSession = withContext(Dispatchers.IO) { authApexAccount(email, password, isSignUp) }
                                    session = newSession
                                    prefs.edit().putString("access_token", newSession.accessToken).putString("refresh_token", newSession.refreshToken).putString("email", newSession.email).putString("user_id", newSession.userId).apply()
                                    refreshWallet(newSession)
                                } catch (e: Exception) { errorText = e.message ?: "Could not authenticate." }
                                finally { busy = false }
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Violet)
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(if (isSignUp) "CREATE ACCOUNT" else "SIGN IN", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { isSignUp = !isSignUp; errorText = null }) {
                    Text(if (isSignUp) "Already registered? Sign in" else "New to Apex? Create an account", color = Gold)
                }
                errorText?.let { Text(it, color = Color(0xFFFF9292), fontSize = 11.sp, lineHeight = 16.sp) }
                Spacer(Modifier.height(20.dp))
                Text("Coins are account-bound. Guest users cannot claim rewards.", color = Muted, fontSize = 10.sp)
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(17.dp))
                ApexMark(62.dp)
                Text("Welcome to Apex", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 10.dp))
                Text(session!!.email, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                Text("ACCOUNT UID", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 14.dp))
                SelectionContainer {
                    Text(session!!.userId, color = Muted, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
                Spacer(Modifier.height(17.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).padding(18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("APEX COINS", color = Gold, fontSize = 9.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold)
                        Text(coins.toString(), fontSize = 28.sp, fontWeight = FontWeight.Black)
                        Text("Secure account balance", color = Muted, fontSize = 9.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("SAVED SERIES", color = Muted, fontSize = 9.sp, letterSpacing = 1.3.sp)
                        Text(savedCount.toString(), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(15.dp)) {
                    Text("TELEGRAM ACCOUNT", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(if (telegramLinked) "Telegram connected" else "Connect your Telegram account", fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                    Text("Linking connects Telegram to this signed-in Apex account. It does not replace your email login or change your wallet.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 5.dp))
                    Button(
                        onClick = {
                            val active = session ?: return@Button
                            telegramLinkBusy = true
                            telegramStatus = null
                            scope.launch {
                                try {
                                    val result = withContext(Dispatchers.IO) { createTelegramLink(active.accessToken) }
                                    telegramLinked = result.optBoolean("linked")
                                    telegramLinkUrl = result.optString("bot_url").takeIf { it.startsWith("https://t.me/") }
                                    telegramStatus = if (telegramLinked) "Your Telegram account is already connected." else "Open the bot link and press START within 10 minutes."
                                    if (telegramLinkUrl != null) {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(telegramLinkUrl)))
                                    }
                                } catch (e: Exception) {
                                    telegramStatus = e.message ?: "Telegram linking could not start."
                                } finally { telegramLinkBusy = false }
                            }
                        },
                        enabled = !telegramLinkBusy && !telegramLinked,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Violet)
                    ) {
                        if (telegramLinkBusy) CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text(if (telegramLinked) "CONNECTED" else "CONNECT TELEGRAM", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    }
                    telegramStatus?.let { Text(it, color = Gold, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 7.dp)) }
                    TextButton(onClick = {
                        telegramLinked = false
                        telegramLinkUrl = null
                        telegramStatus = "Tap Connect Telegram to check or create a fresh link."
                    }) { Text("REFRESH LINK STATUS", color = Muted, fontSize = 9.sp) }
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(Color(0xFF263B67), Panel))).padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DAILY CHECK-IN", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(if (checkedIn) "Today's reward collected" else "Claim 10 coins today", fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                        Text("One claim per account per UTC day.", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    Button(
                        onClick = {
                            val active = session ?: return@Button
                            busy = true; statusText = null; errorText = null
                            scope.launch {
                                try {
                                    val result = withContext(Dispatchers.IO) { claimApexDailyCoins(active.accessToken) }
                                    coins = result.optLong("balance", coins)
                                    checkedIn = true
                                    statusText = if (result.optBoolean("already_claimed")) "Already claimed today." else "10 coins added to your account."
                                } catch (e: Exception) { errorText = e.message ?: "Claim failed." }
                                finally { busy = false }
                            }
                        },
                        enabled = !busy && !checkedIn,
                        colors = ButtonDefaults.buttonColors(containerColor = Violet, disabledContainerColor = Color(0xFF1A2944)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
                    ) { Text(if (busy) "WAIT" else if (checkedIn) "CLAIMED" else "+10", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
                statusText?.let { Text(it, color = Gold, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp)) }
                errorText?.let { Text(it, color = Color(0xFFFF9292), fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp)) }
                Text("Additional missions remain unavailable until their completion can be verified by the server. This prevents unsupported coin claims.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
                OutlinedButton(onClick = onOpenReportIssue, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("REPORT AN ISSUE", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                TextButton(onClick = {
                    val token = session?.accessToken.orEmpty()
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val connection = (URL("$SUPABASE_URL/auth/v1/logout").openConnection() as HttpURLConnection).apply {
                                    requestMethod = "POST"
                                    connectTimeout = 8000
                                    readTimeout = 8000
                                    setRequestProperty("apikey", SUPABASE_PUBLISHABLE_KEY)
                                    setRequestProperty("Authorization", "Bearer $token")
                                }
                                try { connection.responseCode } finally { connection.disconnect() }
                            }
                        }
                    }
                    prefs.edit().clear().apply()
                    session = null; password = ""; coins = 0; checkedIn = false; statusText = null; errorText = null
                }, modifier = Modifier.padding(top = 8.dp)) { Text("SIGN OUT", color = Gold, fontWeight = FontWeight.Bold) }
                Text("Coins are non-redeemable in-app points.", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 8.dp, bottom = 18.dp))
            }
        }
    }
}

@Composable
fun RewardMission(
    title: String,
    description: String,
    reward: Int,
    id: String,
    claimed: Boolean,
    enabled: Boolean = true,
    onClaim: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Panel).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Violet.copy(alpha = .18f)), contentAlignment = Alignment.Center) {
            Text("✦", color = Gold, fontSize = 17.sp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(description, color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 3.dp))
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("+$reward", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("COINS", color = Muted, fontSize = 8.sp)
            TextButton(onClick = onClaim, enabled = enabled && !claimed, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                Text(if (claimed) "CLAIMED" else if (enabled) "CLAIM" else "LOCKED", fontSize = 9.sp)
            }
        }
    }
}