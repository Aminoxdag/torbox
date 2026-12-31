package com.torbox.manager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import com.torbox.manager.ui.LocalAppLanguage
import com.torbox.manager.ui.AppLanguage
import com.torbox.manager.ui.LocalStrings
import com.torbox.manager.ui.PremiumCard
import com.torbox.manager.ui.PrimaryButton
import com.torbox.manager.ui.theme.TorboxColors

@Composable
fun AuthScreen(
    connecting: Boolean,
    error: String?,
    onConnect: (String) -> Unit,
    onServerSignIn: (String, String) -> Unit = { _, _ -> },
    onServerSignUp: (String, String, String) -> Unit = { _, _, _ -> }
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var serverEmail by remember { mutableStateOf("") }
    var serverPassword by remember { mutableStateOf("") }
    val strings = LocalStrings.current
    val arabic = LocalAppLanguage.current == AppLanguage.ARABIC
    var apiKey by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(72.dp))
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
            if (arabic) "مكتبة TorBox وتنزيلاتك وحسابك\nفي تطبيق أندرويد أصلي فاخر." else "Your TorBox library, downloads and account —\nin one premium native app.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(36.dp))

        PremiumCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text(strings.connectAccount, style = MaterialTheme.typography.titleLarge)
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
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (visible) "Hide key" else "Show key"
                            )
                        }
                    },
                    visualTransformation = if (visible) VisualTransformation.None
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
        Spacer(Modifier.height(18.dp))
        PremiumCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp)) {
                Text(
                    if (arabic) "حساب خادمي — يفتح من أي جهاز" else "Server account — restore anywhere",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (arabic)
                        "سجّل دخولك بحسابك الخادمي (نفس حساب مواقعك) ويرجع مفتاح TorBox تلقائيًا، حتى لو حذفت التطبيق. المفتاح محفوظ مشفّرًا بكلمة مرورك."
                    else
                        "Sign in with your server account (same as your websites) and your TorBox key is restored automatically, even after reinstalling. It is stored encrypted with your password.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = serverEmail,
                    onValueChange = { serverEmail = it },
                    label = { Text(if (arabic) "الإيميل" else "Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = serverPassword,
                    onValueChange = { serverPassword = it },
                    label = { Text(if (arabic) "كلمة المرور" else "Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(Modifier.height(16.dp))
                PrimaryButton(
                    text = if (arabic) "تسجيل الدخول واسترجاع المفتاح" else "Sign in & restore key",
                    onClick = { onServerSignIn(serverEmail, serverPassword) },
                    modifier = Modifier.fillMaxWidth(),
                    loading = connecting,
                    enabled = serverEmail.isNotBlank() && serverPassword.isNotBlank()
                )
                Spacer(Modifier.height(10.dp))
                com.torbox.manager.ui.GhostButton(
                    text = if (arabic) "إنشاء حساب وربط المفتاح اللي فوق" else "Create account & link key above",
                    onClick = { onServerSignUp(serverEmail, serverPassword, apiKey) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                com.torbox.manager.ui.GhostButton(
                    text = if (arabic) "تسجيل الدخول بـ Google" else "Sign in with Google",
                    onClick = {
                        val intent = android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(
                                com.torbox.manager.data.SupabaseVault.googleAuthorizeUrl()
                            )
                        )
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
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
}
