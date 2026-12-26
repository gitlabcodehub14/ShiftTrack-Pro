package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.rememberAsyncImagePainter
import com.example.data.dao.ShiftWithDetails
import com.example.data.entity.*
import com.example.service.ExportResult
import com.example.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

enum class ClientPortalTab(val title: String) {
    INVOICES("Billed Invoices & Hours"),
    VERIFIED_SHIFTS("Verified Shifts Audit"),
    PHOTO_GALLERY("Verified Shift Photos")
}

@Composable
fun ClientPortalScreen(
    user: UserAccountEntity,
    client: ClientEntity?,
    sites: List<JobSiteEntity>,
    allShifts: List<ShiftWithDetails>,
    invoices: List<InvoiceEntity>,
    exportNotification: String?,
    lastExportResult: ExportResult?,
    onExportInvoicePdf: (InvoiceEntity) -> Unit,
    onDownloadShiftReport: (ShiftWithDetails) -> Unit = {},
    onDownloadPhoto: (String, String, String) -> Unit = { _, _, _ -> },
    onDownloadAllShiftPhotos: (ShiftWithDetails) -> Unit = {},
    onOpenFile: (File, String) -> Unit,
    onDismissNotification: () -> Unit,
    onMarkInvoicePaid: (Long) -> Unit,
    onPhotoClick: (String) -> Unit,
    onOpenThemeDialog: (() -> Unit)? = null,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf(ClientPortalTab.INVOICES) }
    var invoiceToPay by remember { mutableStateOf<InvoiceEntity?>(null) }

    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.US) }

    // Client company identification
    val companyName = client?.companyName ?: user.displayName

    // Filter job sites belonging to this client
    val clientSites = remember(sites, client, companyName) {
        sites.filter { site ->
            (client != null && site.clientId == client.id) ||
                    site.clientName.equals(companyName, ignoreCase = true)
        }
    }
    val clientSiteIds = remember(clientSites) { clientSites.map { it.id }.toSet() }

    // Filter ONLY VERIFIED shifts for this client's sites
    val verifiedShifts = remember(allShifts, clientSiteIds, companyName) {
        allShifts.filter { item ->
            item.shift.status == "APPROVED" && (
                    item.shift.jobSiteId in clientSiteIds ||
                            item.jobSite?.clientName.equals(companyName, ignoreCase = true)
                    )
        }
    }

    // Filter invoices for this client
    val clientInvoices = remember(invoices, clientSiteIds, companyName) {
        invoices.filter { inv ->
            inv.jobSiteId in clientSiteIds || inv.clientName.equals(companyName, ignoreCase = true)
        }
    }

    // Filter verified photos from approved shifts
    val verifiedPhotos = remember(verifiedShifts) {
        verifiedShifts.flatMap { shiftItem ->
            shiftItem.photos.map { photo ->
                Triple(photo, shiftItem.jobSite?.name ?: "Job Site", shiftItem.shift.clockInTime)
            }
        }
    }

    // Metric Calculations
    val totalVerifiedHours = remember(verifiedShifts) {
        verifiedShifts.sumOf { item ->
            val grossMs = item.shift.clockOutTime - item.shift.clockInTime
            val netMs = maxOf(0L, grossMs - (item.shift.breakMinutes * 60000L))
            netMs.toDouble() / 3600000.0
        }
    }

    val totalPendingAmount = remember(clientInvoices) {
        clientInvoices.filter { it.status != "PAID" }.sumOf { it.grossAmount }
    }

    // Payment Confirmation Dialog
    if (invoiceToPay != null) {
        val inv = invoiceToPay!!
        Dialog(onDismissRequest = { invoiceToPay = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, RoyalPurple, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "PAY INVOICE #${inv.invoiceNumber}",
                        color = LavenderPurpleLight,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Total Amount Due: $${"%,.2f".format(inv.grossAmount)}",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Billed for ${"%.1f".format(inv.totalHours)} verified hours at $${"%.2f".format(inv.hourlyRate)}/hr",
                        color = GunmetalTextLight,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        color = GunmetalSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Payment Method: Corporate Direct Bank Transfer / Wire",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Confirming this action will record the invoice as PAID in your company portal records.",
                                color = GunmetalTextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { invoiceToPay = null },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel", color = GunmetalTextLight)
                        }
                        Button(
                            onClick = {
                                onMarkInvoicePaid(inv.id)
                                invoiceToPay = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("confirm_pay_invoice_btn")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Confirm Paid", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GunmetalDarkest)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top App Bar
            Surface(
                color = GunmetalDark,
                border = BorderStroke(1.dp, GunmetalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(RoyalPurple),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Business,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = companyName,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = EmeraldSuccess.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "CLIENT PORTAL",
                                        color = EmeraldSuccess,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Verified Billed Hours & Audit Proof",
                                color = GunmetalTextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onOpenThemeDialog != null) {
                            IconButton(
                                onClick = onOpenThemeDialog,
                                modifier = Modifier.testTag("client_theme_switcher_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = "Switch Theme Palette",
                                    tint = LavenderPurpleLight
                                )
                            }
                        }

                        IconButton(
                            onClick = onLogout,
                            modifier = Modifier.testTag("client_logout_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "Log Out",
                                tint = CrimsonAlert
                            )
                        }
                    }
                }
            }

            // Notification Banner for Downloads
            if (exportNotification != null) {
                Surface(
                    color = BloodRed.copy(alpha = 0.9f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DownloadDone, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = exportNotification,
                                color = Color.White,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (lastExportResult != null) {
                            TextButton(
                                onClick = { onOpenFile(lastExportResult.internalFile, "application/pdf") },
                                modifier = Modifier.testTag("client_open_downloaded_pdf_btn")
                            ) {
                                Text("OPEN PDF", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }

                        IconButton(
                            onClick = onDismissNotification,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Summary Metrics Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Total Due Card
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                    border = BorderStroke(1.dp, if (totalPendingAmount > 0) AmberWarning.copy(alpha = 0.6f) else GunmetalBorder),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("AMOUNT DUE", color = GunmetalTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$${"%,.2f".format(totalPendingAmount)}",
                            color = if (totalPendingAmount > 0) AmberWarning else EmeraldSuccess,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (totalPendingAmount > 0) "Payment Pending" else "All Invoices Paid",
                            color = GunmetalTextLight,
                            fontSize = 10.sp
                        )
                    }
                }

                // Verified Billable Hours Card
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                    border = BorderStroke(1.dp, GunmetalBorder),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("VERIFIED HOURS", color = GunmetalTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${"%.1f".format(totalVerifiedHours)} hrs",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${verifiedShifts.size} Approved Shifts",
                            color = GunmetalTextLight,
                            fontSize = 10.sp
                        )
                    }
                }

                // Verified Photos Card
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                    border = BorderStroke(1.dp, GunmetalBorder),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("PROOF PHOTOS", color = GunmetalTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = LavenderPurpleLight, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${verifiedPhotos.size}",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Site Audits on File",
                            color = GunmetalTextLight,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // Tab Navigation Bar
            Surface(
                color = GunmetalDark,
                border = BorderStroke(1.dp, GunmetalBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    ClientPortalTab.values().forEach { tab ->
                        val selected = currentTab == tab
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { currentTab = tab }
                                .padding(vertical = 12.dp)
                                .testTag("client_tab_${tab.name}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = tab.title,
                                color = if (selected) LavenderPurpleLight else GunmetalTextMuted,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .height(3.dp)
                                    .fillMaxWidth(0.8f)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (selected) RoyalPurple else Color.Transparent)
                            )
                        }
                    }
                }
            }

            // Tab Content
            when (currentTab) {
                ClientPortalTab.INVOICES -> {
                    // TAB 1: Billed / Billable Invoices & Hours
                    if (clientInvoices.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Receipt, contentDescription = null, tint = LavenderPurple, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("No Invoices Issued Yet", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "When your service provider verifies shifts and generates official billing records, your payable invoices and downloadable PDF receipts will appear here.",
                                    color = GunmetalTextMuted,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
                        ) {
                            items(clientInvoices) { inv ->
                                val isPaid = inv.status == "PAID"
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            if (isPaid) EmeraldSuccess.copy(alpha = 0.5f) else AmberWarning.copy(alpha = 0.5f),
                                            RoundedCornerShape(14.dp)
                                        ),
                                    colors = CardDefaults.cardColors(containerColor = GunmetalSurface),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        // Header Row
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "INVOICE #${inv.invoiceNumber}",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp
                                                )
                                                Text(
                                                    text = "Issued ${dateFormat.format(Date(inv.createdAt))}",
                                                    color = GunmetalTextMuted,
                                                    fontSize = 11.sp
                                                )
                                            }

                                            Surface(
                                                color = if (isPaid) EmeraldSuccess.copy(alpha = 0.2f) else AmberWarning.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = if (isPaid) "✓ PAID IN FULL" else "⚡ PAYMENT DUE",
                                                    color = if (isPaid) EmeraldSuccess else AmberWarning,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))

                                        // Financial & Billable Details
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text("Verified Billable Hours", color = GunmetalTextMuted, fontSize = 11.sp)
                                                Text("${"%.1f".format(inv.totalHours)} hrs", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            }
                                            Column {
                                                Text("Contract Rate", color = GunmetalTextMuted, fontSize = 11.sp)
                                                Text("$${"%.2f".format(inv.hourlyRate)}/hr", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text("Gross Amount Due", color = GunmetalTextMuted, fontSize = 11.sp)
                                                Text(
                                                    "$${"%,.2f".format(inv.grossAmount)}",
                                                    color = if (isPaid) EmeraldSuccess else AmberWarning,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 16.sp
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(14.dp))

                                        // Action Buttons
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onExportInvoicePdf(inv) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(40.dp)
                                                    .testTag("client_download_pdf_btn_${inv.id}"),
                                                border = BorderStroke(1.dp, LavenderPurple)
                                            ) {
                                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = LavenderPurpleLight, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Download PDF", color = LavenderPurpleLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }

                                            if (!isPaid) {
                                                Button(
                                                    onClick = { invoiceToPay = inv },
                                                    colors = ButtonDefaults.buttonColors(containerColor = BloodRed),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(40.dp)
                                                        .testTag("client_pay_btn_${inv.id}")
                                                ) {
                                                    Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Pay Invoice", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ClientPortalTab.VERIFIED_SHIFTS -> {
                    // TAB 2: Verified Shifts Audit Breakdown
                    if (verifiedShifts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.AccessTime, contentDescription = null, tint = LavenderPurple, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("No Verified Shifts Found", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Only shifts that have been inspected and verified by executive management inside the GPS perimeter are displayed here.",
                                    color = GunmetalTextMuted,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
                        ) {
                            items(verifiedShifts) { item ->
                                val shift = item.shift
                                val grossHours = (shift.clockOutTime - shift.clockInTime).toDouble() / 3600000.0
                                val netHours = maxOf(0.0, grossHours - (shift.breakMinutes / 60.0))

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, GunmetalBorder, RoundedCornerShape(12.dp)),
                                    colors = CardDefaults.cardColors(containerColor = GunmetalSurface),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = item.jobSite?.name ?: "Job Site",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Surface(
                                                color = EmeraldSuccess.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "✓ VERIFIED BY ADMIN",
                                                    color = EmeraldSuccess,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "${dateFormat.format(Date(shift.clockInTime))} • ${timeFormat.format(Date(shift.clockInTime))} to ${timeFormat.format(Date(shift.clockOutTime))}",
                                            color = GunmetalTextLight,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = "Net Billable: ${"%.1f".format(netHours)} hours (${shift.breakMinutes}m meal break deducted)",
                                            color = LavenderPurpleLight,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )

                                        if (shift.workSummary.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Work Performed: ${shift.workSummary}",
                                                color = GunmetalTextMuted,
                                                fontSize = 11.sp
                                            )
                                        }

                                        if (item.photos.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                item.photos.take(4).forEach { photo ->
                                                    Image(
                                                        painter = rememberAsyncImagePainter(model = File(photo.photoUri)),
                                                        contentDescription = photo.caption,
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .border(1.dp, RoyalPurple, RoundedCornerShape(8.dp))
                                                            .clickable { onPhotoClick(photo.photoUri) },
                                                        contentScale = ContentScale.Crop
                                                    )
                                                }
                                                if (item.photos.size > 4) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(GunmetalDark),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text("+${item.photos.size - 4}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onDownloadShiftReport(item) },
                                                modifier = Modifier
                                                    .weight(1.1f)
                                                    .height(38.dp)
                                                    .testTag("download_shift_report_btn_${shift.id}"),
                                                border = BorderStroke(1.dp, LavenderPurple)
                                            ) {
                                                Icon(Icons.Default.Description, contentDescription = null, tint = LavenderPurpleLight, modifier = Modifier.size(15.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Download Report & Notes", color = LavenderPurpleLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }

                                            if (item.photos.isNotEmpty()) {
                                                OutlinedButton(
                                                    onClick = { onDownloadAllShiftPhotos(item) },
                                                    modifier = Modifier
                                                        .weight(0.9f)
                                                        .height(38.dp)
                                                        .testTag("download_shift_photos_btn_${shift.id}"),
                                                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.8f))
                                                ) {
                                                    Icon(Icons.Default.Download, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Photos (${item.photos.size})", color = EmeraldSuccess, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ClientPortalTab.PHOTO_GALLERY -> {
                    // TAB 3: Verified Pictures Gallery
                    if (verifiedPhotos.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = LavenderPurple, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("No Verified Photos Available", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "When field workers submit on-site photo proofs and the administrator verifies them, high-resolution audit pictures will be displayed here.",
                                    color = GunmetalTextMuted,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp)
                        ) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 8.dp),
                                colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                                border = BorderStroke(1.dp, LavenderPurple.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("VERIFIED FIELD AUDIT PROOFS", color = LavenderPurpleLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text("${verifiedPhotos.size} inspected work photos on file", color = GunmetalTextLight, fontSize = 11.sp)
                                    }
                                    Button(
                                        onClick = {
                                            verifiedPhotos.forEach { (photo, site, _) ->
                                                onDownloadPhoto(photo.photoUri, photo.caption, site)
                                            }
                                        },
                                        modifier = Modifier
                                            .height(36.dp)
                                            .testTag("client_download_all_photos_btn"),
                                        colors = ButtonDefaults.buttonColors(containerColor = BloodRed)
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Download All", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(verifiedPhotos) { (photo, siteName, clockIn) ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.dp, GunmetalBorder, RoundedCornerShape(12.dp))
                                            .testTag("client_photo_card_${photo.id}"),
                                        colors = CardDefaults.cardColors(containerColor = GunmetalSurface),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1.2f)
                                                    .clickable { onPhotoClick(photo.photoUri) }
                                            ) {
                                                Image(
                                                    painter = rememberAsyncImagePainter(model = File(photo.photoUri)),
                                                    contentDescription = photo.caption,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                                Surface(
                                                    color = Color.Black.copy(alpha = 0.65f),
                                                    shape = RoundedCornerShape(4.dp),
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(6.dp)
                                                ) {
                                                    Text(
                                                        text = "Tap to view",
                                                        color = Color.White,
                                                        fontSize = 9.sp,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }

                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = siteName,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(
                                                        onClick = { onDownloadPhoto(photo.photoUri, photo.caption, siteName) },
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .testTag("download_photo_btn_${photo.id}")
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Download,
                                                            contentDescription = "Download Photo",
                                                            tint = LavenderPurpleLight,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = dateFormat.format(Date(clockIn)),
                                                    color = GunmetalTextMuted,
                                                    fontSize = 10.sp
                                                )
                                                if (photo.caption.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = photo.caption,
                                                        color = GunmetalTextLight,
                                                        fontSize = 10.sp,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
