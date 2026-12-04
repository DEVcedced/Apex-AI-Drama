package com.devced.apexaidrama

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val Night = Color(0xFF080A12)
private val Panel = Color(0xFF171B2A)
private val Violet = Color(0xFF9B78FF)
private val Gold = Color(0xFFE7C88A)
private val Muted = Color(0xFFA5ADC0)

data class Drama(val title: String, val genre: String, val episodes: Int, val description: String, val tag: String)
private val dramas = listOf(
    Drama("The Last Promise", "Romance • Drama", 16, "Two strangers make a promise that changes both of their lives. A story of trust, timing and second chances.", "EDITOR'S PICK"),
    Drama("Shadow Protocol", "Thriller • Mystery", 12, "A quiet analyst discovers a secret hidden inside a powerful company. Every answer reveals another question.", "TOP THRILLER"),
    Drama("Summer at Midnight", "Romance • Youth", 20, "An unexpected friendship turns one unforgettable summer upside down.", "TRENDING"),
    Drama("Empire of Lies", "Crime • Suspense", 10, "A family empire begins to collapse when an old secret returns.", "NEW SERIES"),
    Drama("Letters to Tomorrow", "Slice of Life • Romance", 8, "A forgotten collection of letters brings two lives together across the years.", "JUST ADDED")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 10, 18)
        window.navigationBarColor = android.graphics.Color.rgb(8, 10, 18)
        setContent { ApexApp() }
    }
}

@Composable
fun ApexApp() {
    var splash by remember { mutableStateOf(true) }
    var tab by remember { mutableStateOf("Home") }
    var selected by remember { mutableStateOf<Drama?>(null) }
    var query by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(Unit) { delay(1700); splash = false }

    MaterialTheme(colorScheme = darkColorScheme(background = Night, surface = Panel, primary = Violet, onBackground = Color.White, onSurface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            when {
                splash -> PremiumSplash()
                selected != null -> DramaDetails(selected!!, saved.contains(selected!!.title),
                    { saved = if (saved.contains(selected!!.title)) saved - selected!!.title else saved + selected!!.title },
                    { selected = null })
                else -> Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        when (tab) {
                            "Search" -> SearchScreen(query, { query = it }) { selected = it }
                            "Watchlist" -> WatchlistScreen(dramas.filter { saved.contains(it.title) }) { selected = it }
                            "Profile" -> ProfileScreen(saved.size)
                            else -> HomeScreen { selected = it }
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
    Box(Modifier.size(size).clip(RoundedCornerShape(size / 3))
        .background(Brush.linearGradient(listOf(Color(0xFFB79AFF), Color(0xFF6540C8), Color(0xFF29204A)))),
        contentAlignment = Alignment.Center) {
        Text("A", color = Color.White, fontSize = (size.value * .58f).sp, fontWeight = FontWeight.Black)
        Box(Modifier.align(Alignment.BottomEnd).padding(7.dp).size(size / 8).clip(CircleShape).background(Gold))
    }
}

@Composable
fun PremiumSplash() {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF171329), Night, Night))),
        contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ApexMark(96.dp)
            Spacer(Modifier.height(22.dp))
            Text("APEX", fontSize = 31.sp, fontWeight = FontWeight.Black, letterSpacing = 8.sp)
            Text("AI  DRAMA", color = Violet, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
            Spacer(Modifier.height(34.dp))
            CircularProgressIndicator(color = Violet, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(16.dp))
            Text("STORIES BEYOND EXPECTATION", color = Muted, fontSize = 9.sp, letterSpacing = 2.sp)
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
fun HomeScreen(onSelect: (Drama) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            BrandHeader("Your drama universe")
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("A WORLD OF", color = Muted, fontSize = 11.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                Text("Stories that stay.", fontSize = 31.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
                Spacer(Modifier.height(18.dp))
                FeaturedCard(dramas.first()) { onSelect(dramas.first()) }
                Spacer(Modifier.height(27.dp))
                Text("Trending now", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("What everyone is watching", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
            }
        }
        itemsIndexed(dramas.drop(1)) { index, drama -> TrendingCard(index + 2, drama) { onSelect(drama) } }
        item { Text("APEX AI DRAMA  •  Stories beyond expectation", color = Muted, fontSize = 10.sp,
            modifier = Modifier.fillMaxWidth().padding(22.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
    }
}

@Composable
fun FeaturedCard(drama: Drama, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF49336F), Color(0xFF24223B), Panel)))
        .clickable { onClick() }.padding(20.dp)) {
        Text("✦  ${drama.tag}     •     APEX ORIGINAL", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Spacer(Modifier.height(42.dp))
        Text(drama.title, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(drama.genre, color = Color(0xFFD2C4FF), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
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
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Violet.copy(alpha = .85f), Color(0xFF27243D), Color(0xFF111522)))),
        contentAlignment = Alignment.Center) {
        Text(drama.title.take(1), color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black)
        Box(Modifier.align(Alignment.BottomEnd).padding(6.dp).size(6.dp).clip(CircleShape).background(Gold))
    }
}

@Composable
fun SearchScreen(query: String, onQuery: (String) -> Unit, onSelect: (Drama) -> Unit) {
    Column {
        BrandHeader("Find your next story")
        Text("Discover", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 20.dp))
        OutlinedTextField(query, onQuery, modifier = Modifier.fillMaxWidth().padding(16.dp),
            placeholder = { Text("Search titles and genres") }, singleLine = true, shape = RoundedCornerShape(16.dp))
        DramaList(dramas.filter { it.title.contains(query, true) || it.genre.contains(query, true) }, onSelect)
    }
}

@Composable
fun WatchlistScreen(list: List<Drama>, onSelect: (Drama) -> Unit) {
    Column {
        BrandHeader("Your saved collection")
        Text("My watchlist", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        if (list.isEmpty()) Text("Your collection is waiting. Save a series to keep it close.", color = Muted, modifier = Modifier.padding(22.dp))
        else DramaList(list, onSelect)
    }
}

@Composable
fun DramaList(list: List<Drama>, onSelect: (Drama) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
        itemsIndexed(list) { index, drama -> TrendingCard(index + 1, drama) { onSelect(drama) } }
    }
}

@Composable
fun DramaDetails(drama: Drama, isSaved: Boolean, onSave: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text("‹   BACK TO DISCOVER", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp,
            modifier = Modifier.clickable { onBack() }.padding(20.dp))
        Box(Modifier.fillMaxWidth().height(245.dp).padding(horizontal = 18.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF59417F), Color(0xFF20243A), Night))), contentAlignment = Alignment.Center) {
            ApexMark(84.dp)
        }
        Column(Modifier.padding(22.dp)) {
            Text(drama.tag, color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text(drama.title, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 7.dp))
            Text("${drama.genre}  •  ${drama.episodes} episodes", color = Violet, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            Text(drama.description, color = Muted, fontSize = 14.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 20.dp))
            Spacer(Modifier.height(25.dp))
            Button(onClick = onSave, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Violet)) {
                Icon(Icons.Default.Bookmark, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isSaved) "SAVED — REMOVE FROM WATCHLIST" else "ADD TO MY WATCHLIST", fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
            Text("Video playback will be enabled when official drama sources are connected.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 18.dp))
        }
    }
}

@Composable
fun ProfileScreen(savedCount: Int) {
    Column(Modifier.fillMaxSize()) {
        BrandHeader("Your Apex account")
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(40.dp))
            ApexMark(88.dp)
            Text("Welcome to Apex", fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 20.dp))
            Text("Your personal drama universe.", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 7.dp))
            Spacer(Modifier.height(30.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("SAVED SERIES", color = Muted, fontSize = 9.sp, letterSpacing = 1.3.sp)
                    Text(savedCount.toString(), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("APP VERSION", color = Muted, fontSize = 9.sp, letterSpacing = 1.3.sp)
                    Text("1.1", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text("APEX AI DRAMA", color = Violet, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, modifier = Modifier.padding(top = 35.dp))
            Text("Stories beyond expectation.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 7.dp))
        }
    }
}
