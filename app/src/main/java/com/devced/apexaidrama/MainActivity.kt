package com.devced.apexaidrama

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF090B12)
private val Panel = Color(0xFF171B27)
private val Accent = Color(0xFF9B72FF)
private val Muted = Color(0xFF9AA3B5)

data class Drama(val title: String, val genre: String, val episodes: Int, val description: String)

private val dramas = listOf(
    Drama("The Last Promise", "Romance • Drama", 16, "Two strangers make a promise that changes both of their lives."),
    Drama("Shadow Protocol", "Thriller • Mystery", 12, "A quiet analyst discovers a secret hidden inside a powerful company."),
    Drama("Summer at Midnight", "Romance • Youth", 20, "An unexpected friendship turns one unforgettable summer upside down."),
    Drama("Empire of Lies", "Crime • Suspense", 10, "A family empire begins to collapse when an old secret returns.")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ApexApp() }
    }
}

@Composable
fun ApexApp() {
    var selectedTab by remember { mutableStateOf("Home") }
    var selectedDrama by remember { mutableStateOf<Drama?>(null) }
    var query by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(setOf<String>()) }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Panel, primary = Accent,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Surface(Modifier.fillMaxSize(), color = Ink) {
            if (selectedDrama != null) {
                DramaDetails(selectedDrama!!, saved.contains(selectedDrama!!.title),
                    onSave = { saved = if (saved.contains(selectedDrama!!.title)) saved - selectedDrama!!.title else saved + selectedDrama!!.title },
                    onBack = { selectedDrama = null })
            } else {
                Column(Modifier.fillMaxSize()) {
                    when (selectedTab) {
                        "Search" -> {
                            Text("Discover dramas", fontSize = 27.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(20.dp))
                            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), placeholder = { Text("Search titles or genres") }, singleLine = true)
                            DramaList(dramas.filter { it.title.contains(query, true) || it.genre.contains(query, true) }) { selectedDrama = it }
                        }
                        "Watchlist" -> {
                            Text("My watchlist", fontSize = 27.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(20.dp))
                            DramaList(dramas.filter { saved.contains(it.title) }) { selectedDrama = it }
                            if (saved.isEmpty()) Text("Saved dramas will appear here.", color = Muted, modifier = Modifier.padding(20.dp))
                        }
                        "Profile" -> ProfileScreen()
                        else -> HomeScreen(onSelect = { selectedDrama = it })
                    }
                    NavigationBar(containerColor = Panel) {
                        val tabs = listOf("Home", "Search", "Watchlist", "Profile")
                        val icons = listOf(Icons.Default.Home, Icons.Default.Search, Icons.Default.Bookmark, Icons.Default.Person)
                        tabs.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(icons[index], contentDescription = tab) },
                                label = { Text(tab) },
                                colors = NavigationBarItemDefaults.colors(selectedIconColor = Accent, indicatorColor = Accent.copy(alpha = .15f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeScreen(onSelect: (Drama) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 18.dp)) {
        item {
            Column(Modifier.padding(20.dp)) {
                Text("APEX", color = Accent, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
                Text("AI DRAMA", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.fillMaxWidth().height(190.dp)
                        .background(Brush.linearGradient(listOf(Color(0xFF4A286F), Color(0xFF171B27))), RoundedCornerShape(22.dp))
                        .padding(20.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column {
                        Text("YOUR NEXT STORY STARTS HERE", color = Color(0xFFE0D4FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Stories worth
staying up for.", fontSize = 27.sp, fontWeight = FontWeight.Bold, lineHeight = 31.sp)
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text("Trending now", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Find your next favourite series", color = Muted, fontSize = 13.sp)
            }
        }
        items(dramas) { drama -> DramaCard(drama, onClick = { onSelect(drama) }) }
    }
}

@Composable
fun DramaList(list: List<Drama>, onSelect: (Drama) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
        items(list) { drama -> DramaCard(drama, onClick = { onSelect(drama) }) }
    }
}

@Composable
fun DramaCard(drama: Drama, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp)
            .background(Panel, RoundedCornerShape(16.dp)).clickable { onClick() }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(76.dp, 92.dp).background(
            Brush.linearGradient(listOf(Accent.copy(alpha = .8f), Color(0xFF252B43))),
            RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Text("A", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White.copy(alpha = .9f))
        }
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(drama.title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(drama.genre, color = Accent, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Text("${drama.episodes} episodes", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 7.dp))
        }
        Text("›", color = Muted, fontSize = 28.sp)
    }
}

@Composable
fun DramaDetails(drama: Drama, isSaved: Boolean, onSave: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("‹  Back", color = Accent, modifier = Modifier.clickable { onBack() }.padding(vertical = 8.dp))
        Spacer(Modifier.height(30.dp))
        Box(Modifier.fillMaxWidth().height(220.dp).background(
            Brush.linearGradient(listOf(Color(0xFF56347D), Color(0xFF20263A))), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center) {
            Text("APEX", fontSize = 42.sp, fontWeight = FontWeight.Black, color = Color.White.copy(alpha = .85f), letterSpacing = 7.sp)
        }
        Spacer(Modifier.height(24.dp))
        Text(drama.title, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Text("${drama.genre}  •  ${drama.episodes} episodes", color = Accent, modifier = Modifier.padding(top = 8.dp))
        Text(drama.description, color = Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 18.dp))
        Spacer(Modifier.height(24.dp))
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
            Text(if (isSaved) "Remove from watchlist" else "Add to watchlist")
        }
        Text("Episode playback will be connected when your drama video sources are added.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 18.dp))
    }
}

@Composable
fun ProfileScreen() {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(88.dp).background(Accent.copy(alpha = .2f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Person, contentDescription = null, tint = Accent, modifier = Modifier.size(48.dp))
        }
        Text("Welcome to Apex", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp))
        Text("Your drama journey starts here.", color = Muted, modifier = Modifier.padding(top = 8.dp))
        Text("Version 1.0", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 24.dp))
    }
}
