package com.devced.apexaidrama

import android.os.Bundle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Night = Color(0xFF0B1020)
private val Panel = Color(0xFF151D31)
private val Violet = Color(0xFFA78BFA)
private val Gold = Color(0xFFF6C86A)
private val Muted = Color(0xFFAAB4C8)

data class Drama(val title: String, val genre: String, val episodes: Int, val description: String, val tag: String, val videoUrl: String? = null)
private val dramas = listOf(
    Drama("The Last Promise", "Romance • Drama", 16, "Two strangers make a promise that changes both of their lives. A story of trust, timing and second chances.", "EDITOR'S PICK"),
    Drama("Shadow Protocol", "Thriller • Mystery", 12, "A quiet analyst discovers a secret hidden inside a powerful company. Every answer reveals another question.", "TOP THRILLER"),
    Drama("Summer at Midnight", "Romance • Youth", 20, "An unexpected friendship turns one unforgettable summer upside down.", "TRENDING"),
    Drama("Empire of Lies", "Crime • Suspense", 10, "A family empire begins to collapse when an old secret returns.", "NEW SERIES"),
    Drama("Letters to Tomorrow", "Slice of Life • Romance", 8, "A forgotten collection of letters brings two lives together across the years.", "JUST ADDED")
)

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
                            "Search" -> SearchScreen(query, { query = it }) { selected = it }
                            "Watchlist" -> WatchlistScreen(dramas.filter { saved.contains(it.title) }) { selected = it }
                            "Profile" -> ProfileScreen(saved.size, exploredToday, onOpenReportIssue = { reportIssue = true })
                            else -> HomeScreen(saved = saved, onToggleSave = { title -> toggleSaved(title) }) { selected = it }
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
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                listOf(Color(0xFF101A35), Color(0xFF18254A), Color(0xFF0B1020))
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.fillMaxWidth().fillMaxHeight(.78f).align(Alignment.TopCenter)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x996D5CE7), Color(0x443B82F6), Color.Transparent)
                    )
                )
        )
        Box(
            Modifier.fillMaxWidth().height(2.dp).align(Alignment.BottomCenter)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0xFF38D6C4), Color(0xFFF6C86A), Color.Transparent)
                    )
                )
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_apex_logo),
                contentDescription = "Apex AI Drama",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(286.dp)
            )
            Spacer(Modifier.height(20.dp))
            Text(
                "THE ULTIMATE DRAMA EXPERIENCE",
                color = Color(0xFFF6C86A),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "WATCH  •  ENJOY  •  MORE",
                color = Color(0xFFEAF0FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(58.dp))
            CircularProgressIndicator(
                color = Color(0xFFF6C86A),
                trackColor = Color(0xFF263B67),
                strokeWidth = 3.dp,
                modifier = Modifier.size(25.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "POWERED BY AI",
                color = Color(0xFFB7AD98),
                fontSize = 9.sp,
                letterSpacing = 2.sp
            )
        }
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
fun HomeScreen(saved: Set<String>, onToggleSave: (String) -> Unit, onSelect: (Drama) -> Unit) {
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
fun SearchScreen(query: String, onQuery: (String) -> Unit, onSelect: (Drama) -> Unit) {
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
                if (drama.videoUrl != null) ApexVideoPlayer(drama.videoUrl)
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
                Spacer(Modifier.height(15.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("YOUR NEXT EPISODE", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(if (drama.videoUrl == null) "Coming soon to Apex" else "Ready to watch",
                            color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 5.dp))
                    }
                    Text(if (drama.videoUrl == null) "NOT AVAILABLE" else "PLAY NOW",
                        color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
                if (drama.videoUrl == null) {
                    Text("This title does not have a video source yet. Episodes will appear here when they are published.",
                        color = Muted, fontSize = 10.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 12.dp))
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

@Composable
fun ProfileScreen(savedCount: Int, hasExploredDrama: Boolean, onOpenReportIssue: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("apex_rewards", android.content.Context.MODE_PRIVATE) }
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var coins by remember { mutableIntStateOf(prefs.getInt("coins", 0)) }
    var claimedDate by remember { mutableStateOf(prefs.getString("claimed_date", "") ?: "") }
    var claimedMissions by remember {
        mutableStateOf(
            if (prefs.getString("mission_date", "") == today)
                prefs.getStringSet("claimed_missions", emptySet())?.toSet() ?: emptySet()
            else emptySet()
        )
    }
    val checkedIn = claimedDate == today

    fun award(amount: Int) {
        coins += amount
        prefs.edit().putInt("coins", coins).apply()
    }

    fun claimMission(id: String, amount: Int) {
        if (!claimedMissions.contains(id)) {
            val updated = claimedMissions + id
            claimedMissions = updated
            prefs.edit()
                .putString("mission_date", today)
                .putStringSet("claimed_missions", updated)
                .apply()
            award(amount)
        }
    }

    Column(Modifier.fillMaxSize()) {
        BrandHeader("Your Apex account")
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))
            ApexMark(72.dp)
            Text("Welcome to Apex", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 12.dp))
            Text("Your personal drama universe.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
            Spacer(Modifier.height(18.dp))

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("APEX COINS", color = Gold, fontSize = 9.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold)
                    Text(coins.toString(), fontSize = 27.sp, fontWeight = FontWeight.Black)
                    Text("Non-redeemable points", color = Muted, fontSize = 9.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("SAVED SERIES", color = Muted, fontSize = 9.sp, letterSpacing = 1.3.sp)
                    Text(savedCount.toString(), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(17.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Daily rewards", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text("Collect coins and complete simple missions", color = Muted, fontSize = 10.sp)
                }
                Text("REWARDS", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Gold.copy(alpha = .12f)).padding(horizontal = 10.dp, vertical = 7.dp))
            }
            Spacer(Modifier.height(10.dp))

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF263B67), Panel))).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("DAILY CHECK-IN", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(if (checkedIn) "Today's reward collected" else "Check in today and get 10 coins", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp))
                    Text("Come back tomorrow for another reward.", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(top = 3.dp))
                }
                Button(
                    onClick = {
                        if (!checkedIn) {
                            claimedDate = today
                            prefs.edit().putString("claimed_date", today).apply()
                            award(10)
                        }
                    },
                    enabled = !checkedIn,
                    colors = ButtonDefaults.buttonColors(containerColor = Violet, disabledContainerColor = Color(0xFF1A2944)),
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp)
                ) { Text(if (checkedIn) "CLAIMED" else "+10", fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }

            Spacer(Modifier.height(15.dp))
            Text("Daily missions", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            RewardMission("Explore a drama", "Open any drama details", 5, "explore",
                claimedMissions.contains("explore"), enabled = hasExploredDrama) {
                claimMission("explore", 5)
            }
            Spacer(Modifier.height(7.dp))
            RewardMission("Build your watchlist", "Save at least one series", 5, "watchlist",
                claimedMissions.contains("watchlist"), enabled = savedCount > 0) {
                claimMission("watchlist", 5)
            }
            Spacer(Modifier.height(7.dp))
            RewardMission("Collection builder", "Save 3 or more series", 10, "collection",
                claimedMissions.contains("collection"), enabled = savedCount >= 3) {
                claimMission("collection", 10)
            }
            Spacer(Modifier.height(7.dp))
            RewardMission("Daily check-in bonus", "Check in first to unlock this mission", 5, "checkin_bonus",
                claimedMissions.contains("checkin_bonus"), enabled = checkedIn) {
                claimMission("checkin_bonus", 5)
            }

            Spacer(Modifier.height(13.dp))
            Text("Coins are currently in-app points only. They cannot be exchanged for cash, GCash, or other money.",
                color = Muted, fontSize = 9.sp, lineHeight = 13.sp, modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = onOpenReportIssue, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Default.ChatBubbleOutline, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("REPORT AN ISSUE", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            Text("APEX AI DRAMA  •  Stories beyond expectation", color = Violet, fontSize = 9.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, modifier = Modifier.padding(top = 13.dp, bottom = 12.dp))
        }
    }
}


@Composable
fun ReportIssueScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(Night).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { onBack() }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("‹", color = Gold, fontSize = 27.sp)
            Text("  BACK TO PROFILE", color = Muted, fontSize = 10.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Spacer(Modifier.weight(1f))
            ApexMark(34.dp)
        }
        Text("Report an issue", color = Color.White, fontSize = 28.sp,
            fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 22.dp))
        Text("Describe the problem. You can send the prepared report to the Apex admin using Telegram or another messaging app.",
            color = Muted, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 7.dp, bottom = 22.dp))
        Text("SUBJECT", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp)
        OutlinedTextField(
            value = subject, onValueChange = { subject = it },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            placeholder = { Text("Example: Video won't play", color = Muted) },
            singleLine = true, shape = RoundedCornerShape(15.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Gold, unfocusedBorderColor = Color(0xFF33415D),
                focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                cursorColor = Gold
            )
        )
        Text("DETAILS", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp, modifier = Modifier.padding(top = 18.dp))
        OutlinedTextField(
            value = description, onValueChange = { description = it },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 150.dp),
            placeholder = { Text("Tell us what happened and how to reproduce it.", color = Muted) },
            minLines = 5, shape = RoundedCornerShape(15.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Gold, unfocusedBorderColor = Color(0xFF33415D),
                focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                cursorColor = Gold
            )
        )
        Button(
            onClick = {
                val report = "APEX AI DRAMA — ISSUE REPORT\n\nSubject: ${subject.trim()}\n\nDetails:\n${description.trim()}"
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Apex AI Drama issue: ${subject.trim()}")
                    putExtra(Intent.EXTRA_TEXT, report)
                }
                context.startActivity(Intent.createChooser(sendIntent, "Send report to Apex admin"))
            },
            enabled = subject.isNotBlank() && description.isNotBlank(),
            modifier = Modifier.fillMaxWidth().padding(top = 22.dp).height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Gold, contentColor = Color(0xFF17120A),
                disabledContainerColor = Color(0xFF303747),
                disabledContentColor = Muted
            )
        ) {
            Icon(Icons.Default.ChatBubbleOutline, contentDescription = null)
            Spacer(Modifier.width(9.dp))
            Text("CONTINUE TO SEND REPORT", fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        Text("This opens your Android share sheet. Select Telegram and choose the Apex admin chat. The report is not sent automatically.",
            color = Muted, fontSize = 10.sp, lineHeight = 15.sp,
            modifier = Modifier.padding(top = 12.dp, bottom = 28.dp))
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