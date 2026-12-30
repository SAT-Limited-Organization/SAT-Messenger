package com.example.ui.screens.legal

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatNavyDark
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val LEGAL_PREFS_NAME = "sat_legal_prefs"
private const val KEY_TERMS_ACCEPTED_VERSION = "terms_accepted_version"
private const val KEY_TERMS_ACCEPTED_AT_MS = "terms_accepted_at_ms"

data class TermsSection(
    val id: String,
    val number: String,
    val category: String,
    val title: String,
    val badge: String,
    val icon: ImageVector,
    val summary: String,
    val clauses: List<String>,
    val note: String? = null
)

val TERMS_SECTIONS: List<TermsSection> = listOf(
    TermsSection(
        id = "acceptance",
        number = "1",
        category = "Account",
        title = "Acceptance of Terms & Eligibility",
        badge = "Binding",
        icon = Icons.Default.Gavel,
        summary = "By installing, accessing, or signing into SAT Messenger (com.satmessenger.satlimited), you agree to these Terms of App Service.",
        clauses = listOf(
            "Agreement Scope: These Terms govern your use of the SAT Messenger Android application, companion desktop client, Cloud Firestore real-time messaging services, WebRTC calling, and SAT Limited AI features operated by SAT Limited Organization.",
            "Authority & Eligibility: You must be legally permitted to enter into binding terms in your jurisdiction (or authorized by your parent, guardian, or SAT Limited administrator) to register and communicate on the platform.",
            "Policy Updates: SAT Limited may update these Terms when new capabilities or security safeguards are released. Continued use of SAT Messenger after an update constitutes acceptance of the revised Terms."
        )
    ),
    TermsSection(
        id = "accounts_usernames",
        number = "2",
        category = "Account",
        title = "Google Sign-In, Accounts & Usernames",
        badge = "Identity",
        icon = Icons.Default.ManageAccounts,
        summary = "Your SAT Messenger identity is authenticated exclusively via Google Sign-In and secured against impersonation.",
        clauses = listOf(
            "Credential Security: Authentication uses Android Credential Manager and Firebase Auth with your Google account. You are responsible for maintaining the security of your device and Google credentials.",
            "Accurate Directory Profile: Your display name, availability status, optional phone number, and primary @username (derived from your verified Google email) must not impersonate another person, colleague, or SAT Limited official.",
            "Secondary @username Policy: Custom secondary @usernames must remain unique across the directory and are subject to platform rate limits (up to 3 edits per active day followed by a 10-day cooldown)."
        )
    ),
    TermsSection(
        id = "acceptable_use",
        number = "3",
        category = "Messaging & AI",
        title = "Acceptable Use, Messaging & Calling Conduct",
        badge = "Conduct",
        icon = Icons.Default.Forum,
        summary = "Communicate respectfully across direct chats, group rooms, 24-hour status stories, voice clips, and WebRTC calls.",
        clauses = listOf(
            "Prohibited Content: You may not transmit unlawful, defamatory, harassing, threatening, abusive, fraudulent, sexually explicit, or malware-bearing content via messages, stickers, GIFs, status stories, or channels.",
            "Anti-Spam & Integrity: Automated scraping, unsolicited bulk messaging, invite-link abuse, denial-of-service attempts, or interference with Cloud Firestore rules and background sync services are strictly prohibited.",
            "Call & Voice Consent: When recording voice notes or participating in 1-on-1, Group, or Community voice/video calls, comply with all applicable workplace and local recording consent laws."
        )
    ),
    TermsSection(
        id = "groups_admins",
        number = "4",
        category = "Groups & Admins",
        title = "Groups, Channels, Communities & Admin Roles",
        badge = "Governance",
        icon = Icons.Default.AdminPanelSettings,
        summary = "Creators and promoted Admins hold elevated authority to manage rooms, subgroups, icons, settings, and invite links.",
        clauses = listOf(
            "Admin Authority: Group, Channel, and Community creators and designated Admins (adminIds) may rename spaces, edit descriptions, update or remove icons, add subgroups or participants, promote or dismiss other admins, and reset shareable invite links.",
            "Creator Protection: Room and community creators retain protected status and cannot have creator ownership stripped by subordinate admins.",
            "Member Responsibility: Admins must exercise moderation and announcement privileges responsibly and respect organizational confidentiality within private rooms."
        )
    ),
    TermsSection(
        id = "sat_limited_ai",
        number = "5",
        category = "Messaging & AI",
        title = "SAT Limited AI & Generated Content",
        badge = "Firebase AI",
        icon = Icons.Default.AutoAwesome,
        summary = "Rules and disclaimers governing SAT Limited AI chat, Google Search grounding, AI Chat Themes, and AI Wallpapers.",
        clauses = listOf(
            "Attested Access Only: SAT Limited AI runs on Firebase AI Logic protected by Firebase App Check. Attempting to spoof App Check tokens, extract backend endpoints, or bypass quota safeguards is prohibited.",
            "Informational Output Disclaimer: AI responses (Smart, Fast, and Reasoning modes), Google Search grounded summaries, and AI-generated themes/wallpapers are provided for productivity assistance and may occasionally be inaccurate or incomplete. Always verify critical technical, legal, financial, or safety information independently.",
            "Responsible Prompts: Do not submit sensitive secrets, regulated third-party PII you lack rights to process, or prompts intended to generate harmful or infringing material."
        ),
        note = "If App Check attestation fails on a device, verify Google Play Services and automatic Date & Time are enabled on an official SAT Messenger build."
    ),
    TermsSection(
        id = "media_permissions",
        number = "6",
        category = "Privacy & Safety",
        title = "User Media, Stickers, Contacts & Permissions",
        badge = "Rights",
        icon = Icons.Default.PermMedia,
        summary = "You retain ownership of content you share while granting SAT Messenger the limited right to transmit it to recipients.",
        clauses = listOf(
            "License to Operate Service: You retain ownership of photos, videos, documents, voice clips, custom stickers, and WhatsApp Sticker Vault imports you upload. You grant SAT Limited a limited, non-exclusive license to store, compress, and transmit that content solely to your intended recipients and rooms.",
            "Third-Party Content Rights: Only import or share stickers, GIFs, images, or files that you own or have permission to distribute.",
            "Optional Device Permissions: Granting Contacts (Find Friends), Microphone, Camera, Notifications, or Run in Background is optional and revocable anytime in Android App Settings; broad storage permissions are never requested."
        )
    ),
    TermsSection(
        id = "privacy_termination",
        number = "7",
        category = "Privacy & Safety",
        title = "Privacy, Compliance Reporting & Account Deletion",
        badge = "Safety",
        icon = Icons.Default.Security,
        summary = "Blocking, compliance reporting, enforcement actions, and permanent self-service account erasure.",
        clauses = listOf(
            "Privacy Controls: Data collection and zero-trust security practices are governed by the SAT Messenger Privacy Policy (docs/privacy.html). Toggle Read Receipts and Last Seen visibility anytime in Profile & Settings.",
            "Moderation & Suspension: Users may block contacts or submit compliance reports directly from conversations. SAT Limited may restrict, suspend, or terminate access for accounts that violate these Terms or threaten platform security.",
            "Self-Service Erasure: You may permanently delete your profile, directory visibility, and private settings at any time via Profile & Settings > Delete Account & Clear Profile."
        )
    ),
    TermsSection(
        id = "updates_disclaimers",
        number = "8",
        category = "Updates & Legal",
        title = "Updates, Availability, Disclaimers & Contact",
        badge = "Legal",
        icon = Icons.Default.SystemUpdate,
        summary = "Distribution channels, service availability warranty disclaimers, limitation of liability, and governance contact.",
        clauses = listOf(
            "Updates & Distribution: Official builds are published for Android and Windows Desktop via GitHub Releases, Google Play, Obtainium, and authorized distribution mirrors. Keep the official signing lineage intact for safe upgrades.",
            "Service Provided 'As Is': While SAT Limited engineers SAT Messenger for high availability across Cloud Firestore, FCM, and WorkManager, uninterrupted or error-free operation cannot be guaranteed across all carrier networks, OEM battery optimizers, or third-party infrastructure.",
            "Limitation of Liability: To the maximum extent permitted by applicable law, SAT Limited Organization shall not be liable for indirect, incidental, consequential, or data-loss damages arising from service interruptions, third-party network failures, or reliance on AI outputs.",
            "Governance Contact: Questions, legal notices, or compliance inquiries may be submitted via the official SAT Messenger repository at github.com/SAT-Limited-Organization/SAT-Messenger/issues."
        )
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsOfServiceScreen(
    onBack: () -> Unit,
    onOpenManual: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(LEGAL_PREFS_NAME, Context.MODE_PRIVATE) }
    var acceptedVersion by remember {
        mutableStateOf(prefs.getString(KEY_TERMS_ACCEPTED_VERSION, null))
    }
    var acceptedAtMs by remember {
        mutableStateOf(prefs.getLong(KEY_TERMS_ACCEPTED_AT_MS, 0L))
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val categories = remember {
        listOf(
            "All",
            "Account",
            "Messaging & AI",
            "Groups & Admins",
            "Privacy & Safety",
            "Updates & Legal"
        )
    }

    val filteredSections = remember(searchQuery, selectedCategory) {
        TERMS_SECTIONS.filter { section ->
            val matchesCategory = selectedCategory == "All" || section.category == selectedCategory
            val matchesQuery = searchQuery.isBlank() ||
                section.title.contains(searchQuery, ignoreCase = true) ||
                section.summary.contains(searchQuery, ignoreCase = true) ||
                section.clauses.any { it.contains(searchQuery, ignoreCase = true) }
            matchesCategory && matchesQuery
        }
    }

    val isCurrentVersionAccepted = acceptedVersion == BuildConfig.VERSION_NAME && acceptedAtMs > 0L
    val acceptedDateFormatted = remember(acceptedAtMs) {
        if (acceptedAtMs > 0L) {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(acceptedAtMs))
        } else {
            null
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("terms_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(SatElectricBlue, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Gavel,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.terms_screen_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.terms_screen_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = SatTeal
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 800.dp)
                    .padding(horizontal = 16.dp)
                    .testTag("terms_lazy_column"),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                // Hero Banner
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SatNavyDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(SatOnlineGreen, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SAT LIMITED GOVERNANCE & LEGAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = SatTeal,
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "SAT Messenger Terms of App Service",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SatTeal.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SatTeal,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("terms_app_version_text")
                                )
                            }
                            com.example.ui.components.BetaVersionBadge()
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "Package: ${BuildConfig.APPLICATION_ID}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "These Terms govern your access to SAT Messenger messaging, Google authentication, Group/Channel/Community administration, WebRTC calls, and SAT Limited AI services.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Acknowledgment Card
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isCurrentVersionAccepted) {
                            SatOnlineGreen.copy(alpha = 0.10f)
                        } else {
                            SatElectricBlue.copy(alpha = 0.10f)
                        }
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isCurrentVersionAccepted) {
                            SatOnlineGreen.copy(alpha = 0.4f)
                        } else {
                            SatElectricBlue.copy(alpha = 0.35f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isCurrentVersionAccepted) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Default.Policy
                                },
                                contentDescription = null,
                                tint = if (isCurrentVersionAccepted) SatOnlineGreen else SatElectricBlue,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isCurrentVersionAccepted) {
                                    "Terms Acknowledged"
                                } else {
                                    "Review & Acknowledge Terms"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isCurrentVersionAccepted && acceptedDateFormatted != null) {
                                "You acknowledged Terms of App Service for v${BuildConfig.VERSION_NAME} on $acceptedDateFormatted."
                            } else {
                                "Using SAT Messenger or signing in with Google constitutes acceptance of these Terms of App Service."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    prefs.edit()
                                        .putString(KEY_TERMS_ACCEPTED_VERSION, BuildConfig.VERSION_NAME)
                                        .putLong(KEY_TERMS_ACCEPTED_AT_MS, now)
                                        .apply()
                                    acceptedVersion = BuildConfig.VERSION_NAME
                                    acceptedAtMs = now
                                },
                                enabled = !isCurrentVersionAccepted,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isCurrentVersionAccepted) SatOnlineGreen else SatElectricBlue
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("terms_acknowledge_button")
                            ) {
                                Text(
                                    text = if (isCurrentVersionAccepted) {
                                        "Acknowledged"
                                    } else {
                                        "Acknowledge Terms"
                                    }
                                )
                            }
                            if (onOpenManual != null) {
                                OutlinedButton(
                                    onClick = onOpenManual,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("terms_open_manual_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = SatTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Manual")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search terms (e.g. AI, Privacy, Admin, Account)...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SatElectricBlue
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("terms_search_field")
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(categories) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SatElectricBlue,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            if (filteredSections.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No terms match \"$searchQuery\"",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Try clearing the filter or searching for 'AI', 'admin', or 'privacy'.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredSections, key = { it.id }) { section ->
                    TermsSectionCard(
                        section = section,
                        initiallyExpanded = section.number == "1" || searchQuery.isNotBlank()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
            }
        }
    }
}

@Composable
private fun TermsSectionCard(
    section: TermsSection,
    initiallyExpanded: Boolean
) {
    var expanded by remember(section.id, initiallyExpanded) { mutableStateOf(initiallyExpanded) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable { expanded = !expanded }
            .testTag("terms_card_${section.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(SatElectricBlue.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = section.icon,
                        contentDescription = null,
                        tint = SatElectricBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SatTeal.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = section.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = SatTeal,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = section.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "${section.number}. ${section.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse section" else "Expand section",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = section.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (expanded) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    section.clauses.forEach { clause ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(6.dp)
                                    .background(SatTeal, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = clause,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                section.note?.let { noteText ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SatElectricBlue.copy(alpha = 0.10f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = SatElectricBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = noteText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
