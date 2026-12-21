package com.phoneuse.organism

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoneuse.R
import com.phoneuse.i18n.localized
import com.phoneuse.ui.theme.PuColors
import com.phoneuse.ui.theme.pu
import kotlinx.coroutines.launch

/**
 * High-contrast colours for the sign-in surfaces (alpha113). On a light background every label is black or dark
 * grey and the confirm button is a solid near-black block with white text; on dark it is the inverse. Contrast of
 * text is at least 7:1 and of borders at least 3:1 (WCAG AA for UI components).
 */
internal object AuthColors {
    fun strongText(c: PuColors) = if (c.dark) Color.White else Color(0xFF111111)
    fun softText(c: PuColors) = if (c.dark) Color(0xFFD6D6D6) else Color(0xFF3D3D3D)
    fun border(c: PuColors) = if (c.dark) Color(0xFF9A9A9A) else Color(0xFF6B6B6B)
    fun confirmBg(c: PuColors) = if (c.dark) Color.White else Color(0xFF111111)
    fun confirmText(c: PuColors) = if (c.dark) Color.Black else Color.White
    fun field(c: PuColors) = if (c.dark) Color(0xFF121212) else Color.White
}

@Composable
private fun confirmButtonColors(c: PuColors) = ButtonDefaults.buttonColors(
    containerColor = AuthColors.confirmBg(c), contentColor = AuthColors.confirmText(c),
    disabledContainerColor = if (c.dark) Color(0xFF5A5A5A) else Color(0xFFBDBDBD),
    disabledContentColor = if (c.dark) Color(0xFFE0E0E0) else Color(0xFF2B2B2B),
)

@Composable
private fun SecondaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    val c = pu
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, AuthColors.border(c)),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = AuthColors.field(c), contentColor = AuthColors.strongText(c)),
    ) { Text(text, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = AuthColors.strongText(c)) }
}

@Composable
private fun ConfirmButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    val c = pu
    Button(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = confirmButtonColors(c),
    ) { Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
}

internal fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(context, "Could not open $url", Toast.LENGTH_SHORT).show() }
}

/** The plan row, ChatGPT/Grok style: the real plan from /api/app/config; Upgrade only for the free plan. */
@Composable
fun SubscriptionCard(state: TerhonAccount.State) {
    val c = pu
    val context = LocalContext.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.line, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Subscription", Modifier.weight(1f), fontSize = 13.sp, color = AuthColors.softText(c))
            if (state.paid) {
                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(c.accent).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("Active", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
                }
            }
        }
        Text("Terhon " + state.planLabel, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = AuthColors.strongText(c))
        val detail = when {
            !state.signedIn -> "Sign in to see your plan."
            state.unlimited -> "Unlimited usage"
            state.max > 0 -> "Balance: " + fmt(state.balance) + " of " + fmt(state.max)
            state.paid -> "All Pro features are available."
            else -> "Free plan with daily limits."
        }
        Text(detail, fontSize = 13.5.sp, color = AuthColors.softText(c))
        state.badge?.let { Text(it, fontSize = 12.5.sp, color = AuthColors.softText(c)) }
        if (state.signedIn) {
            Spacer(Modifier.height(4.dp))
            if (state.paid) SecondaryButton("Manage subscription", { openUrl(context, "https://terhon.com/settings") })
            else ConfirmButton("Upgrade to Pro", { openUrl(context, "https://terhon.com/pricing") })
        }
    }
}

private fun fmt(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else String.format(java.util.Locale.US, "%.2f", v)

@Composable
fun TerhonAccountPanel(compact: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = pu
    val status by TerhonAccount.status.collectAsState()
    val strong = AuthColors.strongText(c)
    val soft = AuthColors.softText(c)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = strong, unfocusedTextColor = strong, disabledTextColor = soft,
        focusedLabelColor = strong, unfocusedLabelColor = soft, disabledLabelColor = soft,
        focusedBorderColor = strong, unfocusedBorderColor = AuthColors.border(c), cursorColor = strong,
        focusedContainerColor = AuthColors.field(c), unfocusedContainerColor = AuthColors.field(c),
        focusedPlaceholderColor = soft, unfocusedPlaceholderColor = soft,
    )
    var manage by remember { mutableStateOf(false) }
    val avatar by produceState<android.graphics.Bitmap?>(null, status.accountId, status.image) {
        value = null
        if (status.signedIn) value = ProfileAvatar.load(status.image)
    }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var emailForm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var browserError by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { TerhonAccount.refresh(context) }
    Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 0.dp else 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (status.signedIn) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(c.bubble), contentAlignment = Alignment.Center) {
                    val photo = avatar
                    if (photo != null) Image(photo.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Text((status.name ?: status.email ?: "T").trim().take(1).uppercase(), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = strong)
                }
                Column(Modifier.weight(1f)) {
                    Text(status.name ?: "Terhon", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = strong)
                    status.email?.let { Text(it, fontSize = 13.sp, color = soft) }
                }
            }
            if (status.message.isNotEmpty() && status.message != "Signed in to Terhon") Text(status.message, fontSize = 13.sp, color = soft)
            SubscriptionCard(status)
            TextButton(onClick = { manage = !manage }) { Text(localized(if (manage) "Hide" else "Manage account"), color = strong) }
            if (manage) {
                SecondaryButton("Account settings on terhon.com", { openUrl(context, "https://terhon.com/settings") })
                TextButton(onClick = { scope.launch { TerhonAccount.forget(context); manage = false } }) {
                    Text(localized("Sign out"), color = c.danger, fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            if (status.message.isNotEmpty()) Text(status.message, fontSize = 14.sp, color = if (status.message.contains("fail", true) || status.message.contains("expired", true)) c.danger else strong)
            ConfirmButton(localized("Continue with Google"), enabled = !busy, onClick = {
                scope.launch {
                    busy = true
                    browserError = false
                    try { context.startActivity(TerhonAccount.google(context)) }
                    catch (_: Exception) { browserError = true }
                    finally { busy = false }
                }
            })
            if (browserError) Text("Could not open the browser.", color = c.danger, fontSize = 13.5.sp)
            SecondaryButton(localized("Sign in with email"), { emailForm = !emailForm })
            if (emailForm) {
                OutlinedTextField(email, { email = it }, colors = fieldColors, label = { Text(localized("Email")) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(password, { password = it }, colors = fieldColors, label = { Text(localized("Password")) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done), modifier = Modifier.fillMaxWidth())
                ConfirmButton(if (busy) "Signing in..." else localized("Sign in"), enabled = !busy && email.isNotBlank() && password.isNotEmpty(), onClick = {
                    scope.launch {
                        busy = true
                        val pass = password
                        password = ""
                        try { TerhonAccount.email(context, email, pass) } finally { busy = false }
                    }
                })
                TextButton(onClick = { openUrl(context, "https://terhon.com/forgot-password") }) { Text("Forgot password?", color = strong) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text("No account yet?", fontSize = 14.sp, color = soft)
                TextButton(onClick = { openUrl(context, "https://terhon.com/signup") }) {
                    Text(localized("Create account"), color = strong, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun TerhonWelcome(onContinue: () -> Unit) {
    val c = pu
    val state by TerhonAccount.status.collectAsState()
    var offlineOpen by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(c.bg).windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Image(painterResource(if (c.dark) R.drawable.terhon_logo_dark else R.drawable.terhon_logo), "Terhon", Modifier.size(72.dp))
        Text("Terhon", color = AuthColors.strongText(c), fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text("Your assistant, online and offline", color = AuthColors.softText(c), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        TerhonAccountPanel()
        if (state.signedIn) ConfirmButton("Continue", onContinue)
        else SecondaryButton("Continue without an account", onContinue)
        HorizontalDivider(color = c.line, modifier = Modifier.padding(vertical = 8.dp))
        TextButton(onClick = { offlineOpen = !offlineOpen }, modifier = Modifier.fillMaxWidth()) {
            Text(if (offlineOpen) "Hide offline setup" else "Offline model (optional)", color = AuthColors.strongText(c), fontWeight = FontWeight.Medium)
        }
        if (offlineOpen) OfflineModelPanel()
        Text("By continuing you agree to the Terms and Privacy Policy on terhon.com.", fontSize = 12.sp, color = AuthColors.softText(c), textAlign = TextAlign.Center)
    }
}
