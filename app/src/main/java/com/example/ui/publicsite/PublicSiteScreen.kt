package com.example.ui.publicsite

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import kotlinx.coroutines.launch

enum class PublicPage(val title: String, val inMenu: Boolean = true) {
    HOME("Home"), ABOUT("About Us"), FEATURES("Features"), HOW("How It Works"), CONTACT("Contact Us"), HELP("Help Centre"),
    PRIVACY("Privacy Policy"), TERMS("Terms of Service"), COOKIES("Cookie Policy")
}

private val moduleIcons: Map<String, ImageVector> = mapOf(
    "layout-dashboard" to Icons.Default.Dashboard, "sprout" to Icons.Default.Grass, "bird" to Icons.Default.Pets, "wrench" to Icons.Default.Build,
    "wallet" to Icons.Default.AccountBalanceWallet, "users" to Icons.Default.People, "store" to Icons.Default.Storefront,
    "calendar-check" to Icons.Default.EventAvailable, "sparkles" to Icons.Default.AutoAwesome, "bar-chart-3" to Icons.Default.BarChart,
    "bell" to Icons.Default.Notifications, "settings" to Icons.Default.Settings
)

/**
 * The public face of the app, shown to people who are not signed in. It never shows farm data. Signed-in users never
 * see it: the app routes them straight to their dashboard. "Sign In" and "Get Started" hand over to the existing AuthScreen.
 */
@Composable
fun PublicSiteScreen(onSignIn: () -> Unit, onCreateAccount: () -> Unit) {
    val context = LocalContext.current
    val content = remember { PublicContent.load(context) }
    var page by rememberSaveable { mutableStateOf(PublicPage.HOME) }
    var menuOpen by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    LaunchedEffect(page) { scroll.scrollTo(0) }
    BackHandler(enabled = page != PublicPage.HOME) { page = PublicPage.HOME }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("public_site")) {
        Surface(shadowElevation = 3.dp, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).clickable { page = PublicPage.HOME }, verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.shambahub_logo), null, Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(8.dp))
                        Text(content.config.brand, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ShambaGreen900)
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }, Modifier.testTag("public_menu")) { Icon(Icons.Default.Menu, "Open menu") }
                        DropdownMenu(menuOpen, { menuOpen = false }) {
                            PublicPage.entries.forEach { p ->
                                DropdownMenuItem(text = { Text(p.title, fontWeight = if (p == page) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = { page = p; menuOpen = false }, modifier = Modifier.testTag("public_menu_${p.name.lowercase()}"))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSignIn, Modifier.weight(1f).testTag("public_sign_in")) { Text("Sign In") }
                    Button(onClick = onCreateAccount, Modifier.weight(1f).testTag("public_get_started"),
                        colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800)) { Text("Get Started") }
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(scroll)) {
            when (page) {
                PublicPage.HOME -> HomePage(content, onSignIn, onCreateAccount) { page = it }
                PublicPage.ABOUT -> AboutPage(content, onCreateAccount)
                PublicPage.FEATURES -> FeaturesPage(content, onCreateAccount)
                PublicPage.HOW -> HowPage(content, onCreateAccount)
                PublicPage.CONTACT -> ContactPage(content)
                PublicPage.HELP -> HelpPage(content) { page = it }
                PublicPage.PRIVACY -> LegalPage(content, content.privacy, true) { page = it }
                PublicPage.TERMS -> LegalPage(content, content.terms, false) { page = it }
                PublicPage.COOKIES -> LegalPage(content, content.cookies, false) { page = it }
            }
            Footer(content) { page = it }
        }
    }
}

@Composable private fun H1(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = ShambaGreen900, modifier = modifier.semantics { heading() })
@Composable private fun H2(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ShambaGreen900, modifier = modifier.padding(top = 20.dp, bottom = 6.dp).semantics { heading() })
@Composable private fun Body(text: String, modifier: Modifier = Modifier) = Text(text, style = MaterialTheme.typography.bodyMedium, modifier = modifier.padding(vertical = 3.dp))
@Composable private fun Bullets(items: List<String>) = Column(Modifier.padding(top = 4.dp)) {
    items.forEach { Row(Modifier.padding(vertical = 3.dp)) { Text("•  ", fontWeight = FontWeight.Bold, color = ShambaGreen700); Text(it, style = MaterialTheme.typography.bodyMedium) } }
}
@Composable private fun Pad(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().padding(16.dp), content = content)

@Composable
private fun HomePage(c: PublicContent, onSignIn: () -> Unit, onCreate: () -> Unit, go: (PublicPage) -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Image(painterResource(R.drawable.public_hero), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(ShambaGreen900.copy(alpha = 0.92f), ShambaGreen900.copy(alpha = 0.55f)))))
        Column(Modifier.padding(horizontal = 20.dp, vertical = 36.dp)) {
            Text(c.heroTitle, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(12.dp))
            Text(c.heroDescription, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.95f))
            Spacer(Modifier.height(8.dp))
            Text(c.heroValue, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onCreate, colors = ButtonDefaults.buttonColors(containerColor = HarvestGold), modifier = Modifier.testTag("hero_get_started")) { Text("Get Started") }
                Button(onClick = onSignIn, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = ShambaGreen900), modifier = Modifier.testTag("hero_sign_in")) { Text("Sign In") }
            }
        }
    }
    Pad {
        H2("12 modules, one platform")
        c.modules.forEach { ModuleCard(it, compact = true) }
        TextButton(onClick = { go(PublicPage.FEATURES) }) { Text("See every capability") }
        H2("How it works")
        c.steps.forEachIndexed { i, s -> StepRow(i + 1, s) }
        H2("Built to help farmers farm better")
        c.benefits.forEach { b -> Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.CheckCircle, null, tint = ShambaGreen600); Spacer(Modifier.width(10.dp)); Text(b, fontWeight = FontWeight.Medium) } }
    }
    Column(Modifier.fillMaxWidth().background(ShambaGreen800).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Start managing your farm with ShambaHub", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(6.dp))
        Text("Create an account, register your farm and record your first activity today.", color = Color.White.copy(alpha = 0.9f))
        Spacer(Modifier.height(14.dp))
        Button(onClick = onCreate, colors = ButtonDefaults.buttonColors(containerColor = HarvestGold)) { Text("Create Account") }
    }
}

@Composable
private fun ModuleCard(m: SiteModule, compact: Boolean) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(ShambaGreen50), contentAlignment = Alignment.Center) {
                    Icon(moduleIcons[m.icon] ?: Icons.Default.Dashboard, null, tint = ShambaGreen800)
                }
                Spacer(Modifier.width(12.dp))
                Column { Text(m.name, fontWeight = FontWeight.Bold, color = ShambaGreen900); Text(m.summary, style = MaterialTheme.typography.bodySmall) }
            }
            if (!compact) Bullets(m.capabilities)
        }
    }
}

@Composable
private fun StepRow(n: Int, s: Titled) = Row(Modifier.padding(vertical = 8.dp)) {
    Box(Modifier.size(32.dp).clip(CircleShape).background(HarvestGold), contentAlignment = Alignment.Center) { Text("$n", color = Color.White, fontWeight = FontWeight.Bold) }
    Spacer(Modifier.width(12.dp))
    Column { Text(s.title, fontWeight = FontWeight.Bold, color = ShambaGreen900); Text(s.body, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun CtaButton(label: String, onClick: () -> Unit) = Button(onClick = onClick, Modifier.padding(top = 16.dp), colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800)) { Text(label) }

@Composable
private fun AboutPage(c: PublicContent, onCreate: () -> Unit) = Pad {
    val a = c.about
    H1("About ${c.config.brand}"); Body(a.intro)
    H2("Background"); Body(a.background)
    H2("Our mission"); Body(a.mission)
    H2("Our vision"); Body(a.vision)
    H2("Core values"); a.values.forEach { Body("${it.title}: ${it.body}") }
    H2("The problem we address"); Body(a.problem)
    H2("Supporting different farming operations"); a.operations.forEach { Body("${it.title}: ${it.body}") }
    H2("Who it is for"); Bullets(a.audience)
    CtaButton("Create your account", onCreate)
}

@Composable
private fun FeaturesPage(c: PublicContent, onCreate: () -> Unit) = Pad {
    H1("Features")
    Body("Twelve modules that work together, so a record entered once shows up wherever it is needed: in Finance, in Reports and in your alerts.")
    c.modules.forEach { ModuleCard(it, compact = false) }
    CtaButton("Get Started", onCreate)
}

@Composable
private fun HowPage(c: PublicContent, onCreate: () -> Unit) = Pad {
    H1("How ShambaHub works"); Body("From your first sign-in to everyday decisions: six steps.")
    Spacer(Modifier.height(8.dp)); c.steps.forEachIndexed { i, s -> StepRow(i + 1, s) }
    CtaButton("Get Started", onCreate)
}

@Composable
private fun HelpPage(c: PublicContent, go: (PublicPage) -> Unit) = Pad {
    H1("Help Centre"); Body("Answers about the features ShambaHub offers today.")
    c.faqs.map { it.group }.distinct().forEach { g ->
        H2(g)
        c.faqs.filter { it.group == g }.forEach { f ->
            var open by remember { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { open = !open }) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(f.q, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) "Collapse" else "Expand")
                    }
                    if (open) Body(f.a)
                }
            }
        }
    }
    H2("Still need help?"); Body("Send us a message and we will get back to you.")
    CtaButton("Contact support") { go(PublicPage.CONTACT) }
}

@Composable
private fun LegalPage(c: PublicContent, d: LegalDoc, isPrivacy: Boolean, go: (PublicPage) -> Unit) = Pad {
    H1(d.title); Body(d.summary)
    Text("Last updated: ${c.config.legalUpdated}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    d.sections.forEachIndexed { i, s ->
        H2("${i + 1}. ${s.heading}")
        s.paragraphs.forEach { Body(it) }
        if (s.bullets.isNotEmpty()) Bullets(s.bullets)
        if (s.heading == "Contact") {
            val email = (if (isPrivacy) c.config.privacyEmail.ifBlank { c.config.supportEmail } else c.config.supportEmail)
            if (email.isNotBlank()) Body("Email: $email")
            if (c.config.phone.isNotBlank()) Body("Phone: ${c.config.phone}")
            if (c.config.location.isNotBlank()) Body("Location: ${c.config.location}")
            TextButton(onClick = { go(PublicPage.CONTACT) }) { Text("Open the Contact page") }
        }
    }
}

@Composable
private fun ContactPage(c: PublicContent) = Pad {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf(ContactInput()) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var status by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // text, isError
    var sending by remember { mutableStateOf(false) }
    val tbc = "To be confirmed"
    H1("Contact us"); Body("Questions, feedback or support requests: send us a message.")
    OutlinedTextField(input.name, { input = input.copy(name = it.take(ContactForm.NAME_MAX)) }, Modifier.fillMaxWidth().padding(top = 8.dp).testTag("contact_name"), label = { Text("Name") }, singleLine = true, isError = "name" in errors, supportingText = { errors["name"]?.let { Text(it) } })
    OutlinedTextField(input.email, { input = input.copy(email = it.take(ContactForm.EMAIL_MAX)) }, Modifier.fillMaxWidth().testTag("contact_email"), label = { Text("Email") }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email), isError = "email" in errors, supportingText = { errors["email"]?.let { Text(it) } })
    OutlinedTextField(input.subject, { input = input.copy(subject = it.take(ContactForm.SUBJECT_MAX)) }, Modifier.fillMaxWidth().testTag("contact_subject"), label = { Text("Subject") }, singleLine = true, isError = "subject" in errors, supportingText = { errors["subject"]?.let { Text(it) } })
    OutlinedTextField(input.message, { input = input.copy(message = it.take(ContactForm.MESSAGE_MAX)) }, Modifier.fillMaxWidth().testTag("contact_message"), label = { Text("Message") }, minLines = 5, isError = "message" in errors,
        supportingText = { Text(errors["message"] ?: "${input.message.length}/${ContactForm.MESSAGE_MAX}") })
    Button(
        enabled = !sending, modifier = Modifier.padding(top = 8.dp).testTag("contact_send"), colors = ButtonDefaults.buttonColors(containerColor = ShambaGreen800),
        onClick = {
            errors = ContactForm.validate(input)
            if (errors.isNotEmpty()) return@Button
            val wait = ContactForm.cooldownRemaining(ContactForm.lastSent(context), System.currentTimeMillis())
            if (wait > 0) { status = "Please wait ${(wait + 999) / 1000} seconds before sending another message." to true; return@Button }
            if (!ContactForm.isAvailable(context)) {
                val to = c.config.supportEmail
                status = if (to.isBlank()) "Messages cannot be sent from this app yet because contact details have not been configured." to true
                else {
                    context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(to)}?subject=${Uri.encode(input.subject.trim())}&body=${Uri.encode(input.message.trim() + "\n\n" + input.name.trim() + " <" + input.email.trim() + ">")}")))
                    "Opening your email app to send this message." to false
                }
                return@Button
            }
            sending = true; status = null
            scope.launch {
                runCatching { ContactForm.submit(context, input) }.fold({
                    ContactForm.markSent(context, System.currentTimeMillis()); input = ContactInput()
                    status = "Thank you. Your message has been sent and we will reply by email." to false
                }, {
                    status = (if (it.message?.contains("PERMISSION_DENIED", true) == true) "We could not accept that message right now. If you just sent one, please wait a minute and try again."
                    else "Your message could not be sent. Check your connection and try again.") to true
                })
                sending = false
            }
        }
    ) { Text(if (sending) "Sending…" else "Send message") }
    status?.let { (t, err) -> Text(t, Modifier.padding(top = 8.dp).testTag("contact_status"), color = if (err) MaterialTheme.colorScheme.error else ShambaGreen800, fontWeight = FontWeight.Medium) }
    H2("Other ways to reach us")
    Body("Support email: ${c.config.supportEmail.ifBlank { tbc }}")
    Body("Phone: ${c.config.phone.ifBlank { tbc }}")
    Body("Location: ${c.config.location.ifBlank { tbc }}")
}

@Composable
private fun Footer(c: PublicContent, go: (PublicPage) -> Unit) {
    Column(Modifier.fillMaxWidth().background(ShambaGreen900).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.shambahub_logo), null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(8.dp)); Text(c.config.brand, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Text(c.config.tagline, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(PublicPage.ABOUT, PublicPage.FEATURES, PublicPage.HOW, PublicPage.HELP, PublicPage.CONTACT).forEach { p -> TextButton(onClick = { go(p) }) { Text(p.title, color = Color.White) } }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(PublicPage.PRIVACY, PublicPage.TERMS, PublicPage.COOKIES).forEach { p -> TextButton(onClick = { go(p) }, modifier = Modifier.testTag("footer_${p.name.lowercase()}")) { Text(p.title, color = HarvestGoldLight) } }
        }
        if (c.config.social.isNotEmpty()) {
            val ctx = LocalContext.current
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                c.config.social.forEach { (n, url) -> TextButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }) { Text(n.replaceFirstChar { it.uppercase() }, color = Color.White) } }
            }
        }
        listOf(c.config.supportEmail, c.config.phone, c.config.location).filter { it.isNotBlank() }.forEach { Text(it, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall) }
        Text("© ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} ${c.config.operatorName.ifBlank { c.config.brand }}. All rights reserved.", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 10.dp))
    }
}
