package com.devced.apexaidrama

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ReportIssueScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var category by remember { mutableStateOf("Bug or crash") }
    var details by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(Night).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("‹  BACK", color = Gold, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable { onBack() }.padding(vertical = 8.dp))
        Text("Report an issue", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        Text("Describe what happened. Your message will be shared using an app on your device; choose Telegram if you want to send it there.",
            color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        Text("CATEGORY", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        var expanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(category, modifier = Modifier.weight(1f))
                Text("⌄")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                listOf("Bug or crash", "Video playback", "Account or rewards", "Content issue", "Suggestion", "Other").forEach {
                    DropdownMenuItem(text = { Text(it) }, onClick = { category = it; expanded = false })
                }
            }
        }
        Text("WHAT HAPPENED?", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = details, onValueChange = { details = it; error = false },
            modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp),
            placeholder = { Text("Include the screen, steps, and any error message…") },
            shape = RoundedCornerShape(16.dp)
        )
        Text("CONTACT (OPTIONAL)", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = email, onValueChange = { email = it },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Email or Telegram username") }, shape = RoundedCornerShape(14.dp))
        if (error) Text("Add a short description before sharing.", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
        Button(
            onClick = {
                if (details.isBlank()) {
                    error = true
                } else {
                    val message = "APEX AI DRAMA — ISSUE REPORT\nCategory: $category\nContact: ${email.ifBlank { "Not provided" }}\n\n$details"
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Apex AI Drama issue report")
                        putExtra(Intent.EXTRA_TEXT, message)
                    }
                    context.startActivity(Intent.createChooser(intent, "Send report with"))
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)
        ) { Text("SHARE REPORT", fontWeight = FontWeight.Bold) }
        Text("The app does not silently transmit reports. Review the message in your selected app before sending.",
            color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
    }
}
