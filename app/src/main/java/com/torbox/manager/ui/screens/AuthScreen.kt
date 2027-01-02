package com.torbox.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.torbox.manager.ui.AppLanguage
import com.torbox.manager.ui.GhostButton
import com.torbox.manager.ui.LocalAppLanguage
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.PremiumCard
import com.torbox.manager.ui.PrimaryButton
import com.torbox.manager.ui.theme.TorboxColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    connecting: Boolean,
    error: String?,
    onConnect: (String) -> Unit,
    onServerSignIn: (String, String) -> Unit = { _, _ -> },
    onServerSignUp: (String, String, String) -> Unit = { _, _, _ -> }
) {
    val strings = LocalStrings.current
    val arabic = LocalAppLanguage.current == AppLanguage.ARABIC
    var apiKey by remember { mutableStateOf("") }
    var keyVisible by remember { mutableStateOf(false) }
    var showSignIn by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(64.dp))
        Box(
            Modifier.size(96.dp).clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(TorboxColors.Primary, TorboxColors.Secondary))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "T",
                color = Color(0xFF032117),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black
            )
        }
        Spacer(Modifier.height(26.dp))
        Text("Torbox Manager", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            if (arabic) "مكتبة TorBox وتنزيلاتك وحسابك\nفي تطبيق أندرويد أصلي فاخر."
            else "Your TorBox library, downloads and account —\nin one premium native app.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(36.dp))

        // Primary path: server-account sign-in.
        PremiumCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    if (arabic) "هل لديك حساب؟" else "Already have an account?",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (arabic)
                        "سجّل دخولك بحسابك الخادمي (نفس حساب مواقعك) ويرجع مفتاح TorBox تلقائيًا، حتى لو حذفت التطبيق."
                    else
                        "Sign in with your server account (same as your websites) and your TorBox key is restored automatically, even after reinstalling.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(18.dp))
                PrimaryButton(
                    text = if (arabic) "تسجيل دخول" else "Sign in",
                    onClick = { showSignIn = true },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Login
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text(
                if (arabic) "أو" else "or",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.width(12.dp))
            HorizontalDivider(Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))

        // Alternative path: paste the TorBox API key directly.
        PremiumCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    if (arabic) "اربط بمفتاح API مباشرة" else "Connect with an API key instead",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (arabic)
                        "الصق مفتاح TorBox API من torbox.app ← الإعدادات. " +
                            "يُتحقق منه عبر الـAPI الرسمي ثم يُشفَّر بـAndroid Keystore على هذا الجهاز فقط."
                    else
                        "Paste your TorBox API key from torbox.app → Settings. " +
                            "It is validated against the official API, then encrypted " +
                            "with Android Keystore on this device only.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text(strings.apiKey) },
                    leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { keyVisible = !keyVisible }) {
                            Icon(
                                if (keyVisible) Icons.Filled.VisibilityOff
                                else Icons.Filled.Visibility,
                                contentDescription = if (keyVisible) "Hide key" else "Show key"
                            )
                        }
                    },
                    visualTransformation = if (keyVisible) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TorboxColors.Primary,
                        focusedLabelColor = TorboxColors.Primary
                    )
                )
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(error, color = TorboxColors.Danger, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(18.dp))
                PrimaryButton(
                    text = if (connecting) "…" else strings.connect,
                    onClick = { onConnect(apiKey) },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Lock,
                    loading = connecting,
                    enabled = apiKey.isNotBlank()
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            if (arabic)
                "المفتاح لا يغادر هذا الجهاز إلا إلى api.torbox.app، ولا يُكتب في السجلات أو الكود."
            else
                "The key never leaves this device except to api.torbox.app, " +
                    "and is never written to logs or source code.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(40.dp))
    }

    if (showSignIn) {
        SignInSheet(
            connecting = connecting,
            error = error,
            apiKeyPresent = apiKey.isNotBlank(),
            onDismiss = { showSignIn = false },
            onServerSignIn = onServerSignIn,
            onServerSignUp = { email, password -> onServerSignUp(email, password, apiKey) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignInSheet(
    connecting: Boolean,
    error: String?,
    apiKeyPresent: Boolean,
    onDismiss: () -> Unit,
    onServerSignIn: (String, String) -> Unit,
    onServerSignUp: (String, String) -> Unit
) {
    val arabic = LocalAppLanguage.current == AppLanguage.ARABIC
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
        ) {
            Text(
                if (arabic) "تسجيل دخول" else "Sign in",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (arabic)
                    "حسابك الخادمي — نفس حساب مواقعك. مفتاح TorBox محفوظ مشفّرًا بكلمة مرورك ويرجع تلقائيًا."
                else
                    "Your server account — same as your websites. Your TorBox key is stored encrypted with your password and restored automatically.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(if (arabic) "الإيميل" else "Email") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TorboxColors.Primary,
                    focusedLabelColor = TorboxColors.Primary
                )
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(if (arabic) "كلمة المرور" else "Password") },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            if (passwordVisible) Icons.Filled.VisibilityOff
                            else Icons.Filled.Visibility,
                            contentDescription = if (arabic) {
                                if (passwordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور"
                            } else {
                                if (passwordVisible) "Hide password" else "Show password"
                            }
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None
                else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                isError = error != null,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TorboxColors.Primary,
                    focusedLabelColor = TorboxColors.Primary
                )
            )
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(error, color = TorboxColors.Danger, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = if (arabic) "تسجيل الدخول واسترجاع المفتاح" else "Sign in & restore key",
                onClick = { onServerSignIn(email, password) },
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Filled.Login,
                loading = connecting,
                enabled = email.isNotBlank() && password.isNotBlank()
            )
            Spacer(Modifier.height(10.dp))
            GhostButton(
                text = if (arabic) "إنشاء حساب وربط مفتاح API" else "Create account & link API key",
                onClick = { onServerSignUp(email, password) },
                modifier = Modifier.fillMaxWidth()
            )
            if (!apiKeyPresent) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (arabic)
                        "لإنشاء حساب جديد: الصق مفتاح TorBox API في خانة «اربط بمفتاح API مباشرة» خلف هذه الورقة أولًا، ثم ارجع هنا."
                    else
                        "To create an account, paste your TorBox API key in the \"Connect with an API key\" field behind this sheet first, then come back here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(Modifier.height(16.dp))
            // Google provider is not enabled in Supabase yet — shown disabled,
            // never as a working sign-in path.
            OutlinedButton(
                onClick = {},
                enabled = false,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                )
            ) {
                Text(
                    if (arabic) "تسجيل الدخول بـ Google" else "Sign in with Google",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (arabic)
                    "Google غير مفعّل بعد — يحتاج تفعيل مزوّد Google في Supabase أولًا."
                else
                    "Google is not enabled yet — the Google provider must be activated in Supabase first.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
