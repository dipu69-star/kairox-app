package io.github.dipu69_star.kairox.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dipu69_star.kairox.R
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.theme.SkyBlue
import kotlinx.coroutines.delay

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import io.github.dipu69_star.kairox.ui.theme.SkyDeep
import kotlin.math.sin

@Composable
fun LogoMark(size: Int = 84) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape(size / 4))
            .background(Brush.linearGradient(listOf(Color(0xFF0A1120), Color(0xFF0C4A6E)))),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_anifam_logo),
            contentDescription = "KaiRox",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(size / 4))
        )
    }
}

@Composable
fun SplashScreen(onDone: () -> Unit) {
    LaunchedEffect(Unit) { delay(1400); onDone() }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B1120), Color(0xFF082F49)))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LogoMark(96)
            Spacer(Modifier.height(18.dp))
            Text("KaiRox", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
            Text("Stream Anime Without Limits", color = SkyBlue, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(28.dp))
            CircularProgressIndicator(color = SkyBlue, modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
        }
    }
}

@Composable
fun WelcomeScreen(onLogin: () -> Unit, onRegister: () -> Unit, onGuest: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LogoMark(104)
        Spacer(Modifier.height(20.dp))
        Text("Welcome to KaiRox", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Discover, stream and share anime with a worldwide community. Guests can explore everything — sign in to post, chat and build your list.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(32.dp))
        Button(onClick = onLogin, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Log In", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onRegister, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Create Account")
        }
        TextButton(onClick = onGuest) { Text("Continue as Guest") }
    }
}


// ---------- Glass login / sign-up (2.0.9) ----------
// Soft blue gradient, floating translucent bubbles and a frosted-glass card,
// matching Md's reference video. Auth logic is unchanged; only these two
// screens look different. One lightweight Canvas + one infinite transition,
// which stops automatically when the screen leaves composition.

private val GlassInk = Color(0xFF12314D)
private val GlassInkSoft = Color(0xFF4A6B84)

private data class Bubble(val x: Float, val y: Float, val r: Float, val phase: Float)

private val Bubbles = listOf(
    Bubble(0.10f, 0.18f, 16f, 0.0f), Bubble(0.86f, 0.14f, 11f, 1.3f),
    Bubble(0.93f, 0.34f, 18f, 2.1f), Bubble(0.05f, 0.42f, 12f, 0.7f),
    Bubble(0.16f, 0.66f, 20f, 2.8f), Bubble(0.90f, 0.62f, 14f, 1.9f),
    Bubble(0.78f, 0.82f, 10f, 0.4f), Bubble(0.08f, 0.86f, 13f, 3.4f),
    Bubble(0.30f, 0.08f, 8f, 1.1f), Bubble(0.66f, 0.06f, 9f, 2.5f),
    Bubble(0.97f, 0.52f, 8f, 3.0f), Bubble(0.03f, 0.58f, 9f, 1.6f),
    Bubble(0.24f, 0.94f, 11f, 0.9f), Bubble(0.58f, 0.92f, 8f, 2.2f),
)

@Composable
private fun BubbleBackground() {
    val transition = rememberInfiniteTransition(label = "bubbles")
    val t by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "bubbleFloat"
    )
    Canvas(Modifier.fillMaxSize()) {
        // Large glossy water blobs left/right of the card (reference video),
        // slowly wobbling; small bubbles float above them.
        val wob = sin(t * 6.283f)
        val leftC = Offset(-size.width * 0.10f, size.height * (0.62f + 0.014f * wob))
        val leftR = size.width * (0.46f + 0.012f * wob)
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFBAE6FD).copy(alpha = 0.85f), SkyBlue.copy(alpha = 0.45f), SkyDeep.copy(alpha = 0.25f)),
                center = Offset(leftC.x + leftR * 0.35f, leftC.y - leftR * 0.35f), radius = leftR
            ), leftR, leftC
        )
        drawCircle(Color.White.copy(alpha = 0.55f), leftR * 0.16f,
            Offset(leftC.x + leftR * 0.55f, leftC.y - leftR * 0.55f))
        val rightC = Offset(size.width * 1.08f, size.height * (0.40f - 0.014f * sin(t * 6.283f + 1f)))
        val rightR = size.width * (0.40f - 0.010f * wob)
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFBAE6FD).copy(alpha = 0.80f), SkyBlue.copy(alpha = 0.40f), SkyDeep.copy(alpha = 0.22f)),
                center = Offset(rightC.x - rightR * 0.35f, rightC.y - rightR * 0.35f), radius = rightR
            ), rightR, rightC
        )
        drawCircle(Color.White.copy(alpha = 0.50f), rightR * 0.15f,
            Offset(rightC.x - rightR * 0.55f, rightC.y - rightR * 0.55f))
        drawCircle(Color.White.copy(alpha = 0.35f), size.width * 0.30f,
            Offset(size.width * 0.85f, size.height * 0.08f))
        for (b in Bubbles) {
            val dy = sin(t * 6.283f + b.phase) * 14f
            val center = Offset(size.width * b.x, size.height * b.y + dy)
            drawCircle(Color.White.copy(alpha = 0.14f), b.r, center)
            drawCircle(Color.White.copy(alpha = 0.65f), b.r, center, style = Stroke(2f))
            drawCircle(Color.White.copy(alpha = 0.75f), b.r * 0.28f,
                Offset(center.x - b.r * 0.35f, center.y - b.r * 0.35f))
        }
    }
}

@Composable
private fun GlassAuthScaffold(
    title: String,
    subtitle: String,
    signUp: Boolean,
    onToggle: (Boolean) -> Unit,
    onBack: () -> Unit,
    bottomPadding: Int = 16,
    success: Boolean = false,
    successName: String = "",
    content: @Composable ColumnScope.() -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val enter by animateFloatAsState(if (shown) 1f else 0f, tween(550), label = "authEnter")
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFFF2FAFF), Color(0xFFD6EEFC), Color(0xFFBFE6FB)))
        )
    ) {
        BubbleBackground()
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .statusBarsPadding().imePadding().padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = bottomPadding.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(42.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.65f))
                        .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = GlassInk) }
                Spacer(Modifier.weight(1f))
                Text("KaiRox", color = SkyDeep, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(42.dp))
            }
            Spacer(Modifier.height(30.dp))
            Box(
                Modifier.fillMaxWidth().graphicsLayer {
                    alpha = enter
                    translationY = (1f - enter) * 56f
                }
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 36.dp)
                        .shadow(18.dp, RoundedCornerShape(28.dp))
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color.White.copy(alpha = 0.68f))
                        .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(28.dp))
                        .animateContentSize(tween(350))
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(22.dp))
                    Text(if (success) "Welcome back" else title, color = GlassInk, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text(if (success) "Signed in as $successName" else subtitle, color = GlassInkSoft, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    if (success) {
                        Text("Taking you to your profile…", color = SkyDeep, fontSize = 14.sp,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 18.dp))
                    } else {
                    // Pill Sign In / Sign Up toggle
                    Row(
                        Modifier.fillMaxWidth().clip(CircleShape)
                            .background(Color(0xFFD9EEFB).copy(alpha = 0.85f)).padding(4.dp)
                    ) {
                        listOf(false to "Sign In", true to "Sign Up").forEach { (isSignUp, label) ->
                            val selected = signUp == isSignUp
                            Box(
                                Modifier.weight(1f).clip(CircleShape)
                                    .then(
                                        if (selected) Modifier.background(
                                            Brush.horizontalGradient(listOf(SkyBlue, SkyDeep)), CircleShape
                                        ) else Modifier
                                    )
                                    .clickable { if (!selected) onToggle(isSignUp) }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    label,
                                    color = if (selected) Color.White else GlassInkSoft,
                                    fontWeight = FontWeight.Bold, fontSize = 14.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    content()
                    }
                }
                // Glossy blue avatar bubble overlapping the card top.
                val checkScale by animateFloatAsState(if (success) 1.15f else 1f, tween(450), label = "checkPop")
                Box(
                    Modifier.align(Alignment.TopCenter).size(72.dp)
                        .graphicsLayer { scaleX = checkScale; scaleY = checkScale }
                        .shadow(12.dp, CircleShape).clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFF7DD3FC), SkyBlue, SkyDeep)))
                        .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(if (success) Icons.Filled.Check else Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.size(if (success) 42.dp else 36.dp))
                    Box(
                        Modifier.align(Alignment.TopStart).offset(x = 14.dp, y = 9.dp)
                            .size(16.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.55f))
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun GlassField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onToggleVisible: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true,
        label = { Text(label) },
        leadingIcon = { Icon(icon, null, tint = SkyDeep, modifier = Modifier.size(20.dp)) },
        trailingIcon = if (isPassword && onToggleVisible != null) {
            {
                IconButton(onClick = onToggleVisible) {
                    Icon(
                        if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        if (passwordVisible) "Hide password" else "Show password",
                        tint = GlassInkSoft, modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else null,
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SkyBlue,
            unfocusedBorderColor = Color(0xFFB9D9EE),
            focusedContainerColor = Color.White.copy(alpha = 0.78f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.55f),
            focusedTextColor = GlassInk,
            unfocusedTextColor = GlassInk,
            cursorColor = SkyDeep,
            focusedLabelColor = SkyDeep,
            unfocusedLabelColor = GlassInkSoft,
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun GlassGradientButton(text: String, icon: ImageVector, busy: Boolean, onClick: () -> Unit) {
    // Press -> button morphs narrower with spinner inside (reference video).
    val widthFraction by animateFloatAsState(if (busy) 0.30f else 1f, tween(380), label = "btnMorph")
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Box(
        Modifier.fillMaxWidth(widthFraction).height(56.dp)
            .shadow(10.dp, CircleShape).clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(SkyBlue, SkyDeep)))
            .clickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(19.dp))
                Spacer(Modifier.size(8.dp))
                Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    }
}

@Composable
fun LoginScreen(state: AppState, onSuccess: () -> Unit, onRegister: () -> Unit, onBack: () -> Unit, bottomPadding: Int = 16) {
    val context = LocalContext.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf(false) }
    val error = localError ?: state.authError
    LaunchedEffect(state.authError) { if (state.authError != null) state.authHold = false }
    LaunchedEffect(success) {
        if (success) { delay(1700); state.authHold = false; onSuccess() }
    }
    LaunchedEffect(state.authBusy) {
        if (!state.authBusy && !success && !state.isSignedIn) state.authHold = false
    }
    GlassAuthScaffold(
        title = "Login",
        subtitle = "Welcome back! Please login to continue.",
        signUp = false,
        onToggle = { onRegister() },
        onBack = { state.authHold = false; onBack() },
        bottomPadding = bottomPadding,
        success = success,
        successName = state.userName,
    ) {
        GlassField(email, { email = it; localError = null; state.authError = null }, "Email", Icons.Filled.Email, KeyboardType.Email)
        Spacer(Modifier.height(12.dp))
        GlassField(password, { password = it; localError = null; state.authError = null }, "Password", Icons.Filled.Lock,
            KeyboardType.Password, isPassword = true, passwordVisible = passwordVisible,
            onToggleVisible = { passwordVisible = !passwordVisible })
        if (error != null) Text(error, color = Color(0xFFDC2626), fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        if (state.authNotice != null) Text(state.authNotice!!, color = SkyDeep, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(20.dp))
        GlassGradientButton("Login", Icons.AutoMirrored.Filled.Login, state.authBusy) {
            localError = when {
                !email.contains("@") -> "Enter a valid email address."
                password.length < 6 -> "Password must be at least 6 characters."
                else -> null
            }
            if (localError == null) { state.authHold = true; state.signInEmail(email, password) { success = true } }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { state.resetPassword(email) }) {
                Text("Forgot password?", color = SkyDeep, fontSize = 13.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f), color = Color(0xFFB9D9EE))
            Text("  Or continue with  ", color = GlassInkSoft, fontSize = 12.sp)
            HorizontalDivider(Modifier.weight(1f), color = Color(0xFFB9D9EE))
        }
        Spacer(Modifier.height(14.dp))
        Box(
            Modifier.fillMaxWidth().height(52.dp).clip(CircleShape)
                .background(Color.White.copy(alpha = 0.88f))
                .border(1.dp, Color(0xFFB9D9EE), CircleShape)
                .clickable(enabled = !state.authBusy) { state.authHold = true; state.signInGoogle(context) { success = true } },
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("G", color = Color(0xFF4285F4), fontSize = 19.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.size(9.dp))
                Text("Continue with Google", color = GlassInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun RegisterScreen(state: AppState, onSuccess: () -> Unit, onLogin: () -> Unit, onBack: () -> Unit, bottomPadding: Int = 16) {
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf(false) }
    val error = localError ?: state.authError
    LaunchedEffect(state.authError) { if (state.authError != null) state.authHold = false }
    LaunchedEffect(success) {
        if (success) { delay(1700); state.authHold = false; onSuccess() }
    }
    GlassAuthScaffold(
        title = "Create Account",
        subtitle = "Join KaiRox. Your display name is how the community sees you — you can change it later.",
        signUp = true,
        onToggle = { onLogin() },
        onBack = { state.authHold = false; onBack() },
        bottomPadding = bottomPadding,
        success = success,
        successName = username.ifBlank { state.userName },
    ) {
        GlassField(username, { username = it; localError = null; state.authError = null }, "Display name", Icons.Filled.Person)
        Spacer(Modifier.height(12.dp))
        GlassField(email, { email = it; localError = null; state.authError = null }, "Email", Icons.Filled.Email, KeyboardType.Email)
        Spacer(Modifier.height(12.dp))
        GlassField(password, { password = it; localError = null; state.authError = null }, "Password", Icons.Filled.Lock,
            KeyboardType.Password, isPassword = true, passwordVisible = passwordVisible,
            onToggleVisible = { passwordVisible = !passwordVisible })
        Spacer(Modifier.height(12.dp))
        GlassField(confirm, { confirm = it; localError = null; state.authError = null }, "Confirm password", Icons.Filled.Lock,
            KeyboardType.Password, isPassword = true, passwordVisible = passwordVisible,
            onToggleVisible = { passwordVisible = !passwordVisible })
        if (error != null) Text(error, color = Color(0xFFDC2626), fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(20.dp))
        GlassGradientButton("Create Account", Icons.Filled.PersonAdd, state.authBusy) {
            localError = when {
                username.trim().length < 3 -> "Display name must be at least 3 characters."
                !email.contains("@") -> "Enter a valid email address."
                password.length < 6 -> "Password must be at least 6 characters."
                password != confirm -> "Passwords do not match."
                else -> null
            }
            if (localError == null) { state.authHold = true; state.register(username, email, password) { success = true } }
        }
        TextButton(onClick = onLogin) {
            Text("Already have an account? Log in", color = SkyDeep, fontSize = 13.sp)
        }
    }
}
