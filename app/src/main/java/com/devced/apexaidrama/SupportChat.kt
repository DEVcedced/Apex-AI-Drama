package com.devced.apexaidrama
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val API_URL = "https://erexgcvbvchossehranl.supabase.co"
private const val API_KEY = "sb_publishable_UcEBz_Hgbbc4MDbLxmB-NA_0-7Et4iu"
private const val SESSION_PREFS = "apex_support_auth"

data class SupportMessage(val id: Long, val senderRole: String, val message: String, val createdAt: String)
private data class ChatSession(val access: String, val refresh: String, val userId: String, val expiry: Long)

private object ChatApi {
    private fun request(path: String, method: String, token: String? = null, body: JSONObject? = null): String {
        val c = URL(API_URL + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15000
            c.readTimeout = 15000
            c.setRequestProperty("apikey", API_KEY)
            c.setRequestProperty("Accept", "application/json")
            if (token != null) c.setRequestProperty("Authorization", "Bearer " + token)
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = c.responseCode
            val stream = if (status in 200..299) c.inputStream else c.errorStream
            val result = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = runCatching { JSONObject(result).optString("message") }.getOrDefault(result)
                error("Supabase $status: " + detail)
            }
            return result
        } finally { c.disconnect() }
    }

    private fun save(context: Context, json: JSONObject): ChatSession {
        val user = json.optJSONObject("user") ?: error("Supabase returned no user.")
        val access = json.optString("access_token")
        val refresh = json.optString("refresh_token")
        val id = user.optString("id")
        check(access.isNotBlank() && refresh.isNotBlank() && id.isNotBlank()) { "Anonymous sign-in response was incomplete." }
        val expiry = json.optLong("expires_at", System.currentTimeMillis()/1000L + json.optLong("expires_in",3600L))
        context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE).edit()
            .putString("access",access).putString("refresh",refresh).putString("user",id).putLong("expiry",expiry).apply()
        return ChatSession(access,refresh,id,expiry)
    }

    private fun session(context: Context): ChatSession {
        val p = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        val access = p.getString("access",null)
        val refresh = p.getString("refresh",null)
        val user = p.getString("user",null)
        val expiry = p.getLong("expiry",0L)
        if (access != null && refresh != null && user != null && expiry > System.currentTimeMillis()/1000L + 60L)
            return ChatSession(access,refresh,user,expiry)
        if (refresh != null) {
            val renewed = runCatching {
                JSONObject(request("/auth/v1/token?grant_type=refresh_token","POST",body=JSONObject().put("refresh_token",refresh)))
            }.getOrNull()
            if (renewed != null) return save(context,renewed)
        }
        // Anonymous signup creates an authenticated Supabase user without an email/password.
        return save(context,JSONObject(request("/auth/v1/signup","POST",body=JSONObject().put("data",JSONObject()))))
    }

    suspend fun load(context: Context): List<SupportMessage> = withContext(Dispatchers.IO) {
        val s=session(context)
        val rows=JSONArray(request("/rest/v1/support_messages?select=id,sender_role,message,created_at&user_id=eq."+s.userId+"&order=created_at.asc","GET",s.access))
        buildList {
            for (i in 0 until rows.length()) {
                val r=rows.getJSONObject(i)
                add(SupportMessage(r.optLong("id"),r.optString("sender_role"),r.optString("message"),r.optString("created_at")))
            }
        }
    }

    suspend fun send(context: Context, message: String) = withContext(Dispatchers.IO) {
        val s=session(context)
        val body=JSONObject().put("user_id",s.userId).put("sender_id",s.userId).put("sender_role","user").put("message",message)
        request("/rest/v1/support_messages","POST",s.access,body)
    }
}

@Composable
fun SupportChatScreen(onBack: () -> Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<SupportMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        try { messages=ChatApi.load(context); errorText=null }
        catch (e:Exception) { errorText=e.message ?: "Could not load messages." }
        finally { loading=false }
    }
    LaunchedEffect(Unit) { refresh(); while(true) { delay(6000); refresh() } }

    Column(Modifier.fillMaxSize().background(Color(0xFF080A12))) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF171B2A)).padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick=onBack) { Text("‹ Back") }
            Column(Modifier.weight(1f)) {
                Text("Report Chat to Admin",fontWeight=FontWeight.Bold,color=Color.White)
                Text("Private support conversation",fontSize=10.sp,color=Color(0xFFA5ADC0))
            }
            TextButton(onClick={scope.launch { loading=true; refresh() }}) { Text("Refresh") }
        }
        errorText?.let { Text(it,color=Color(0xFFFF9A9A),fontSize=11.sp,modifier=Modifier.padding(12.dp)) }
        if (loading && messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) { CircularProgressIndicator(color=Color(0xFF9B78FF)) }
        } else if (messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp),contentAlignment=Alignment.Center) {
                Text("No messages yet. Describe the issue and send it to the Apex admin team.",color=Color(0xFFA5ADC0),textAlign=TextAlign.Center)
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                items(messages) { msg ->
                    val mine=msg.senderRole=="user"
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=if(mine) Arrangement.End else Arrangement.Start) {
                        Column(Modifier.widthIn(max=300.dp).clip(RoundedCornerShape(16.dp))
                            .background(if(mine) Color(0xFF49336F) else Color(0xFF171B2A)).padding(12.dp)) {
                            Text(if(mine) "You" else "Apex Admin",color=Color(0xFFE7C88A),fontSize=10.sp,fontWeight=FontWeight.Bold)
                            Text(msg.message,color=Color.White,fontSize=13.sp)
                            Text(msg.createdAt.replace("T"," ").take(16),color=Color(0xFFA5ADC0),fontSize=9.sp)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Color(0xFF171B2A)).padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
            OutlinedTextField(value=draft,onValueChange={if(it.length<=4000) draft=it},modifier=Modifier.weight(1f),
                placeholder={Text("Write a message…")},maxLines=4,shape=RoundedCornerShape(14.dp))
            Spacer(Modifier.width(8.dp))
            Button(enabled=draft.isNotBlank()&&!sending,onClick={
                val outgoing=draft.trim()
                scope.launch {
                    sending=true
                    try { ChatApi.send(context,outgoing); draft=""; refresh() }
                    catch(e:Exception) { errorText=e.message ?: "Message could not be sent." }
                    finally { sending=false }
                }
            },colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF9B78FF))) { Text(if(sending) "…" else "Send") }
        }
    }
}
