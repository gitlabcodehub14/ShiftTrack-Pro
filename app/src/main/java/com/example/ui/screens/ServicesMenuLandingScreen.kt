package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.LegalAgreementModal
import com.example.ui.theme.*

data class ServiceOffering(
    val id: String,
    val title: String,
    val category: String,
    val baseHourlyRate: Double,
    val estimatedHours: String,
    val shortDesc: String,
    val includedFeatures: List<String>,
    val icon: ImageVector,
    val popular: Boolean = false
)

val HandymanServicesCatalog = listOf(
    ServiceOffering(
        id = "srv_plumbing",
        title = "Plumbing Fixtures & Pipe Repair",
        category = "Plumbing & Water Systems",
        baseHourlyRate = 85.0,
        estimatedHours = "1.5 - 4.0 hrs",
        shortDesc = "Leak diagnosis, faucet & sink installation, toilet repairs, pipe replacements, and valve checks.",
        includedFeatures = listOf(
            "Complete pressure & leak inspection",
            "Fixture sealing & shut-off valve replacement",
            "Disposal repair and clear water testing",
            "Clean-up and old fixture removal"
        ),
        icon = Icons.Default.Build,
        popular = true
    ),
    ServiceOffering(
        id = "srv_electrical",
        title = "Electrical Fixtures & Wiring",
        category = "Electrical & Safety",
        baseHourlyRate = 95.0,
        estimatedHours = "1.0 - 3.5 hrs",
        shortDesc = "Light fixture installations, ceiling fans, outlets, GFCI replacements, switch boxes, and circuit testing.",
        includedFeatures = listOf(
            "Circuit breaker safety inspection",
            "Grounding & voltage meter testing",
            "Smart switch & dimmer programming",
            "Code-compliant safety clearance"
        ),
        icon = Icons.Default.Bolt,
        popular = true
    ),
    ServiceOffering(
        id = "srv_carpentry",
        title = "Carpentry & Drywall Installation",
        category = "Structural & Framing",
        baseHourlyRate = 80.0,
        estimatedHours = "2.0 - 6.0 hrs",
        shortDesc = "Custom shelving, door hanging, baseboards, drywall patching, framing adjustments, and trim work.",
        includedFeatures = listOf(
            "Laser level measurement & alignment",
            "Seamless drywall tape, mud & sand",
            "Hardware anchoring & reinforcement",
            "Precision wood cut and fit"
        ),
        icon = Icons.Default.Handyman
    ),
    ServiceOffering(
        id = "srv_exterior",
        title = "Exterior & Fence Maintenance",
        category = "Exterior & Property",
        baseHourlyRate = 75.0,
        estimatedHours = "2.0 - 8.0 hrs",
        shortDesc = "Fence post restoration, gate latch alignment, deck repairs, siding patches, and pressure washing prep.",
        includedFeatures = listOf(
            "Weather-resistant hardware & screws",
            "Structural post stabilization",
            "Smooth gate latch swing testing",
            "Perimeter security check"
        ),
        icon = Icons.Default.Fence
    ),
    ServiceOffering(
        id = "srv_consultation",
        title = "On-Site Diagnostic & Project Estimate",
        category = "Consultation & Assessment",
        baseHourlyRate = 0.0,
        estimatedHours = "30 - 45 min",
        shortDesc = "Free on-site walkthrough with Michael (Owner & Field Specialist) to inspect scope, materials, and timeline.",
        includedFeatures = listOf(
            "In-person field assessment by Michael",
            "Written transparent labor & materials breakdown",
            "Detailed timeline estimate with no hidden fees",
            "Direct scheduling coordination with Ryan (Admin)"
        ),
        icon = Icons.Default.FactCheck,
        popular = true
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServicesMenuLandingScreen(
    onNavigateToLogin: () -> Unit,
    onNavigateToJoinWithInvite: () -> Unit,
    onOpenThemeDialog: () -> Unit,
    serviceRates: Map<String, Double> = emptyMap(),
    baseDispatchFee: Double = 45.0,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf("ALL") }
    var expandedServiceId by remember { mutableStateOf<String?>(null) }
    var showLegalModal by remember { mutableStateOf(false) }

    if (showLegalModal) {
        LegalAgreementModal(onDismiss = { showLegalModal = false })
    }

    val activeCatalog = remember(serviceRates) {
        HandymanServicesCatalog.map { srv ->
            val updatedRate = serviceRates[srv.id] ?: srv.baseHourlyRate
            srv.copy(baseHourlyRate = updatedRate)
        }
    }

    // Instant Price Calculator State
    var selectedHours by remember { mutableStateOf(3f) }
    var selectedServiceRate by remember(serviceRates) {
        mutableStateOf(serviceRates["srv_plumbing"] ?: 85.0)
    }
    val baseServiceCallFee = baseDispatchFee // Handyman De Pataz initial dispatch & prep charge

    val categories = listOf("ALL", "Plumbing", "Electrical", "Carpentry", "Exterior", "Free Estimate")

    val filteredServices = remember(selectedCategory, activeCatalog) {
        if (selectedCategory == "ALL") {
            activeCatalog
        } else {
            activeCatalog.filter {
                it.category.contains(selectedCategory, ignoreCase = true) ||
                        it.title.contains(selectedCategory, ignoreCase = true)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.HomeRepairService,
                                contentDescription = "Handyman De Pataz",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "HANDYMAN DE PATAZ",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "Official Services & Transparent Rates",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                actions = {
                    // Theme Switcher Button
                    IconButton(
                        onClick = onOpenThemeDialog,
                        modifier = Modifier.testTag("landing_theme_palette_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Switch Visual Theme",
                            tint = Color.White
                        )
                    }

                    // Portal Login / Portal Access Menu Button
                    Button(
                        onClick = onNavigateToLogin,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .height(36.dp)
                            .testTag("landing_portal_login_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Login,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Portal Sign In",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Existing Client or Team Member?",
                                color = GunmetalTextLight,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sign in to view live shift hours, audit photos & invoices",
                                color = GunmetalTextMuted,
                                fontSize = 10.sp
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = onNavigateToJoinWithInvite,
                                modifier = Modifier.height(36.dp).testTag("landing_join_invite_btn"),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Have Code?",
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = onNavigateToLogin,
                                modifier = Modifier.height(36.dp).testTag("landing_bottom_login_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Log In",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Bottom Footer Legal Hyperlink
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(GunmetalDarkest.copy(alpha = 0.7f))
                            .padding(vertical = 4.dp, horizontal = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = null,
                            tint = LavenderPurpleLight,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Legal: Master Contractor Agreement & Liability Waiver",
                            color = LavenderPurpleLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier
                                .clickable { showLegalModal = true }
                                .testTag("footer_legal_hyperlink")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(6.dp))

                // Hero Banner & Company Introduction
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "LOCAL CRAFTSMANSHIP & INTEGRITY",
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Handyman De Pataz",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Owner-operated field repairs & technical maintenance. Michael leads all technical on-site labor and inspections, while Ryan coordinates administration, schedules, and transparent invoicing.",
                            color = GunmetalTextLight,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // 3 Quick Trust Badges
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TrustBadge(
                                icon = Icons.Default.Verified,
                                label = "Direct Owner",
                                desc = "Michael on-site",
                                modifier = Modifier.weight(1f)
                            )
                            TrustBadge(
                                icon = Icons.Default.GpsFixed,
                                label = "Verified Work",
                                desc = "GPS & Photo Proof",
                                modifier = Modifier.weight(1f)
                            )
                            TrustBadge(
                                icon = Icons.Default.ReceiptLong,
                                label = "Zero Surprises",
                                desc = "Exact Rate Tracking",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Free Consultation & Instant Cost Estimator
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.2.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Text(
                                    text = "FREE ESTIMATE CALCULATOR",
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "Estimate Your Project Cost",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "$0 Consultation",
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Select project scope hours to see projected transparent pricing before booking:",
                            color = GunmetalTextMuted,
                            fontSize = 11.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Estimated Labor Time: ${"%.1f".format(selectedHours)} Hours",
                                color = GunmetalTextLight,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$${selectedServiceRate.toInt()}/hr base",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Slider(
                            value = selectedHours,
                            onValueChange = { selectedHours = it },
                            valueRange = 1f..12f,
                            steps = 21,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.testTag("landing_hours_slider")
                        )

                        // Calculation Breakdown
                        val totalEstimated = baseServiceCallFee + (selectedHours * selectedServiceRate)
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Base Dispatch: $${baseServiceCallFee.toInt()} + ${selectedHours.toInt()}h Labor",
                                        color = GunmetalTextMuted,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = "Projected Range: $${"%.0f".format(totalEstimated * 0.95)} - $${"%.0f".format(totalEstimated * 1.05)}",
                                        color = EmeraldSuccess,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Button(
                                    onClick = onNavigateToJoinWithInvite,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Book Michael", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Category Filter Chips
            item {
                Text(
                    text = "SERVICES & PRICE LIST",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.take(4).forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, fontSize = 11.sp) }
                        )
                    }
                }
            }

            // List of Services Cards
            items(filteredServices) { service ->
                val isExpanded = expandedServiceId == service.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (service.popular) 1.5.dp else 1.dp,
                            color = if (service.popular) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            expandedServiceId = if (isExpanded) null else service.id
                            if (service.baseHourlyRate > 0) {
                                selectedServiceRate = service.baseHourlyRate
                            }
                        }
                        .testTag("service_item_${service.id}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = service.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column {
                                    Text(
                                        text = service.title,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = service.category,
                                        color = GunmetalTextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            // Price Tag
                            Surface(
                                color = if (service.baseHourlyRate > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else EmeraldSuccess.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (service.baseHourlyRate > 0) "$${service.baseHourlyRate.toInt()}/hr" else "FREE",
                                    color = if (service.baseHourlyRate > 0) MaterialTheme.colorScheme.primary else EmeraldSuccess,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = service.shortDesc,
                            color = GunmetalTextLight,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Typical Scope: ${service.estimatedHours}",
                                color = GunmetalTextMuted,
                                fontSize = 11.sp
                            )
                            Text(
                                text = if (isExpanded) "Show Less ▲" else "See Included Scope ▼",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // Expanded breakdown of included features
                        AnimatedVisibility(visible = isExpanded) {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "WHAT'S INCLUDED IN EVERY VISIT:",
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                service.includedFeatures.forEach { feature ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldSuccess,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = feature,
                                            color = GunmetalTextLight,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Company Contact & About Us Footer
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ABOUT HANDYMAN DE PATAZ",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "We are a dedicated 2-person enterprise committed to honesty, exact time tracking, and professional field craftsmanship.",
                            color = GunmetalTextLight,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Michael", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("Company Owner & Sole Technical Field Specialist", color = GunmetalTextMuted, fontSize = 10.sp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Ryan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("Co-Owner & Executive Administrative Operations", color = GunmetalTextMuted, fontSize = 10.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Official Legal Contractor Agreement Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.2.dp, RoyalPurple, RoundedCornerShape(14.dp))
                        .clickable { showLegalModal = true }
                        .testTag("scroll_footer_legal_banner"),
                    colors = CardDefaults.cardColors(containerColor = GunmetalSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(BloodRed)
                                    .border(1.dp, LavenderPurpleLight, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Gavel,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Master Contractor Agreement & Waiver",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = TextDecoration.Underline
                                )
                                Text(
                                    text = "Full liability waivers, latent defect disclaimers & indemnification terms",
                                    color = GunmetalTextMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = LavenderPurpleLight,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Handyman De Pataz • Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        color = GunmetalTextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "All contractor services covered by Master Terms & Liability Declaration",
                        color = GunmetalTextMuted.copy(alpha = 0.7f),
                        fontSize = 9.sp
                    )
                }

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
private fun TrustBadge(
    icon: ImageVector,
    label: String,
    desc: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = desc,
                color = GunmetalTextMuted,
                fontSize = 9.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
