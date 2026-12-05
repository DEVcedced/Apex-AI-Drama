package com.devced.apexaidrama

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val REPORT_API_URL = "https://erexgcvbvchossehranl.supabase.co"
private const val REPORT_API_KEY = "sb_publishable_UcEBz_Hgbbc4MDbLxmB-NA_0-7Et4iu"
private const val REPORT_SESSION_PREFS = "apex_support_auth"

private data class ReportSession(val access: String, val refresh: String, val userId: String, val expiry: Long)
private data class ReportSubmitResult(val reportId: String, val telegramNotified: Boolean)

private object ReportApi {
    private fun request(path: String, method: String, token: String? = null, body: JSONObject? = null, prefer: String? = null): String {
        val connection = URL(REPORT_API_URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("apikey", REPORT_API_KEY)
            connection.setRequestProperty("Accept", "application/json")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (prefer != null) connection.setRequestProperty("Prefer", prefer)
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = runCatching { JSONObject(response).optString("message") }.getOrDefault(response)
                error("Server $status: $detail")
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun saveSession(context: Context, json: JSONObject): ReportSession {
        val user = json.optJSONObject("user") ?: error("Sign-in returned no user.")
        val access = json.optString("access_token")
        val refresh = json.optString("refresh_token")
        val id = user.optString("id")
        check(access.isNotBlank() && refresh.isNotBlank() && id.isNotBlank()) { "Sign-in response was incomplete." }
        val expiry = json.optLong("expires_at", System.currentTimeMillis() / 1000L + json.optLong("expires_in", 3600L))
        context.getSharedPreferences(REPORT_SESSION_PREFS, Context.MODE_PRIVATE).edit()
            .putString("access", access).putString("refresh", refresh).putString("user", id).putLong("expiry", expiry).apply()
        return ReportSession(access, refresh, id, expiry)
    }

    private fun session(context: Context): ReportSession {
        val prefs = context.getSharedPreferences(REPORT_SESSION_PREFS, Context.MODE_PRIVATE)
        val access = prefs.getString("access", null)
        val refresh = prefs.getString("refresh", null)
        val user = prefs.getString("user", null)
        val expiry = prefs.getLong("expiry", 0L)
        if (access != null && refresh != null && user != null && expiry > System.currentTimeMillis() / 1000L + 60L) {
            return ReportSession(access, refresh, user, expiry)
        }
        if (refresh != null) {
            val renewed = runCatching {
                JSONObject(request("/auth/v1/token?grant_type=refresh_token", "POST", body = JSONObject().put("refresh_token", refresh)))
            }.getOrNull()
            if (renewed != null) return saveSession(context, renewed)
        }
        return saveSession(context, JSONObject(request("/auth/v1/signup", "POST", body = JSONObject().put("data", JSONObject()))))
    }

    suspend fun submit(context: Context, category: String, details: String): ReportSubmitResult = withContext(Dispatchers.IO) {
        val session = session(context)
        val reportBody = JSONObject()
            .put("user_id", session.userId)
            .put("reason", category)
            .put("details", details)
        val inserted = request("/rest/v1/reports?select=id", "POST", session.access, reportBody, "return=representation")
        val reportId = runCatching { org.json.JSONArray(inserted).optJSONObject(0)?.optString("id").orEmpty() }.getOrDefault("")
        val telegramText = buildString {
            appendLine("Issue category: $category")
            appendLine("User ID: ${session.userId}")
            appendLine()
            append(details)
        }
        val telegramBody = JSONObject().put("message", telegramText).put("report_id", reportId).put("user", session.userId)
        val notified = runCatching {
            request("/functions/v1/send-report-to-telegram", "POST", session.access, telegramBody)
        }.isSuccess
        ReportSubmitResult(reportId, notified)
    }
}

private data class IssueCategory(val label: String, val databaseValue: String)
private val issueCategories = listOf(
    IssueCategory("Video won't play", "broken_video"),
    IssueCategory("Wrong episode or video", "wrong_episode"),
    IssueCategory("Audio or subtitles", "audio_or_subtitle"),
    IssueCategory("Inappropriate content", "inappropriate_content"),
    IssueCategory("App bug or crash", "other"),
    IssueCategory("Login or account problem", "other"),
    IssueCategory("Rewards problem", "other"),
    IssueCategory("Upload problem", "other"),
    IssueCategory("Other", "other")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportIssueScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf(issueCategories.last()) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var success by remember { mutableStateOf(false) }
    var telegramWarning by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(Color(0xFF080A12))) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF171B2A)).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text("Report an Issue", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Send a problem directly to the Apex admin", color = Color(0xFFA5ADC0), fontSize = 10.sp)
            }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().background(Color(0xFF171B2A), RoundedCornerShape(18.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.BugReport, contentDescription = null, tint = Color(0xFF9B78FF), modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Help us fix the problem", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Your report is saved and forwarded to our Telegram admin inbox.", color = Color(0xFFA5ADC0), fontSize = 11.sp)
                }
            }

            Text("ISSUE CATEGORY", color = Color(0xFFE7C88A), fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
            ExposedDropdownMenuBox(expanded = categoryExpanded, onExpandedChange = { categoryExpanded = !categoryExpanded }) {
                OutlinedTextField(
                    value = category.label,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF9B78FF), unfocusedBorderColor = Color(0xFF454052)
                    )
                )
                ExposedDropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                    issueCategories.forEach { item ->
                        DropdownMenuItem(text = { Text(item.label) }, onClick = {
                            category = item
                            categoryExpanded = false
                        })
                    }
                }
            }

            Text("DESCRIBE THE PROBLEM", color = Color(0xFFE7C88A), fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
            OutlinedTextField(
                value = details,
                onValueChange = { if (it.length <= 3500) details = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp),
                placeholder = { Text("What happened? What were you trying to do? Include any error message you saw.") },
                minLines = 5,
                maxLines = 9,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF9B78FF), unfocusedBorderColor = Color(0xFF454052)
                )
            )
            Text("${details.length}/3500 characters", color = Color(0xFFA5ADC0), fontSize = 10.sp)

            errorText?.let { Text(it, color = Color(0xFFFF8D8D), fontSize = 12.sp) }
            if (success) {
                Text(
                    if (telegramWarning) "Your report was saved successfully, but Telegram notification failed. Your report is still in the admin report database."
                    else "Report submitted. The Apex admin has been notified through Telegram.",
                    color = if (telegramWarning) Color(0xFFFFD27A) else Color(0xFF8FE0B0),
                    fontSize = 13.sp
                )
            }
            Text("Do not include passwords or payment details.", color = Color(0xFFA5ADC0), fontSize = 10.sp)
        }

        Button(
            onClick = {
                val description = details.trim()
                if (description.isBlank()) {
                    errorText = "Please describe the issue before submitting."
                } else {
                    sending = true
                    errorText = null
                    success = false
                    telegramWarning = false
                    scope.launch {
                        try {
                            val result = ReportApi.submit(context, category.databaseValue, "Category: ${category.label}\n\n$description")
                            success = true
                            telegramWarning = !result.telegramNotified
                            details = ""
                        } catch (error: Exception) {
                            errorText = error.message ?: "The report could not be submitted. Please try again."
                        } finally {
                            sending = false
                        }
                    }
                }
            },
            enabled = !sending && details.isNotBlank(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp).height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8055D9), disabledContainerColor = Color(0xFF343044)),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (sending) CircularProgressIndicator(modifier = Modifier.size(19.dp), color = Color.White, strokeWidth = 2.dp)
            else Icon(Icons.Default.Send, contentDescription = null)
            Spacer(Modifier.width(9.dp))
            Text(if (sending) "SENDING REPORT..." else "SUBMIT REPORT", fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }
}
