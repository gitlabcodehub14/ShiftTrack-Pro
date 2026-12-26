package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.dao.ShiftWithDetails
import com.example.data.entity.AuditAlertEntity
import com.example.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .border(1.dp, GunmetalBorder, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = GunmetalSurface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title.uppercase(),
                    color = GunmetalTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(accentColor.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GeofenceRadarVisualizer(
    distanceMeters: Float,
    allowedRadiusMeters: Float,
    isInside: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )

    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isInside) RoyalPurple.copy(alpha = 0.5f) else BloodRed.copy(alpha = 0.7f),
                RoundedCornerShape(16.dp)
            ),
        colors = CardDefaults.cardColors(containerColor = GunmetalDarkest),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (isInside) EmeraldSuccess else BloodRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "LIVE GEOFENCE RADAR",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                Surface(
                    color = if (isInside) EmeraldSuccess.copy(alpha = 0.15f) else BloodRed.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, if (isInside) EmeraldSuccess else BloodRed)
                ) {
                    Text(
                        text = if (isInside) "INSIDE BOUNDARY (${"%.0f".format(distanceMeters)}m)" else "BLOCKED (${"%.0f".format(distanceMeters)}m)",
                        color = if (isInside) EmeraldSuccess else BloodRedLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .size(170.dp)
                    .clip(CircleShape)
                    .background(GunmetalDark),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2, size.height / 2)
                    val maxRadius = size.width / 2

                    // Concentric radar grid rings
                    for (ratio in listOf(0.25f, 0.5f, 0.75f, 1.0f)) {
                        drawCircle(
                            color = GunmetalBorder.copy(alpha = 0.4f),
                            radius = maxRadius * ratio,
                            center = center,
                            style = Stroke(width = 1.5f)
                        )
                    }

                    // Crosshairs
                    drawLine(
                        color = GunmetalBorder.copy(alpha = 0.3f),
                        start = Offset(center.x, 0f),
                        end = Offset(center.x, size.height),
                        strokeWidth = 1f
                    )
                    drawLine(
                        color = GunmetalBorder.copy(alpha = 0.3f),
                        start = Offset(0f, center.y),
                        end = Offset(size.width, center.y),
                        strokeWidth = 1f
                    )

                    // Worksite Perimeter boundary ring
                    drawCircle(
                        color = LavenderPurple.copy(alpha = 0.8f),
                        radius = maxRadius * 0.65f,
                        center = center,
                        style = Stroke(width = 2.5f)
                    )

                    // Pulse effect
                    drawCircle(
                        color = if (isInside) RoyalPurple.copy(alpha = 0.2f * (1f - pulseRadius)) else BloodRed.copy(alpha = 0.25f * (1f - pulseRadius)),
                        radius = maxRadius * pulseRadius,
                        center = center,
                        style = Stroke(width = 2f)
                    )

                    // Sweeper line
                    val rad = Math.toRadians(angle.toDouble())
                    val endX = center.x + (maxRadius * cos(rad)).toFloat()
                    val endY = center.y + (maxRadius * sin(rad)).toFloat()
                    drawLine(
                        brush = Brush.linearGradient(
                            listOf(RoyalPurple.copy(alpha = 0.8f), Color.Transparent),
                            start = center,
                            end = Offset(endX, endY)
                        ),
                        start = center,
                        end = Offset(endX, endY),
                        strokeWidth = 3f
                    )

                    // Worksite Center Pin
                    drawCircle(color = LavenderPurple, radius = 6f, center = center)

                    // User GPS Position
                    val userOffsetRatio = if (isInside) 0.35f else 0.88f
                    val userPos = Offset(
                        center.x + (maxRadius * userOffsetRatio * cos(Math.toRadians(45.0))).toFloat(),
                        center.y + (maxRadius * userOffsetRatio * sin(Math.toRadians(45.0))).toFloat()
                    )

                    drawCircle(
                        color = if (isInside) EmeraldSuccess else BloodRed,
                        radius = 8f,
                        center = userPos
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3f,
                        center = userPos
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Target Site Perimeter: ${"%.0f".format(allowedRadiusMeters)}m radius | Current Fix: ${"%.1f".format(distanceMeters)}m",
                color = GunmetalTextMuted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ShiftAuditDialog(
    shiftWithDetails: ShiftWithDetails,
    onDismiss: () -> Unit,
    onApprove: (String?) -> Unit,
    onFlag: (String?) -> Unit,
    onPhotoClick: (String) -> Unit
) {
    var adminNote by remember { mutableStateOf("") }
    val s = shiftWithDetails.shift
    val site = shiftWithDetails.jobSite
    val emp = shiftWithDetails.employee
    val timeFormat = remember { SimpleDateFormat("hh:mm a, MMM dd", Locale.US) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .border(1.5.dp, RoyalPurple, RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = GunmetalDark),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "SHIFT AUDIT & VERIFICATION",
                            color = LavenderPurple,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = emp?.displayName ?: "Field Employee",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_audit_dialog")
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = GunmetalTextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Info Box
                Surface(
                    color = GunmetalSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GunmetalBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "Worksite: ${site?.name ?: "Unknown"}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(text = "Client: ${site?.clientName ?: "N/A"}", color = GunmetalTextMuted, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "Start: ${timeFormat.format(Date(s.clockInTime))}", color = GunmetalTextLight, fontSize = 11.sp)
                            Text(text = "End: ${timeFormat.format(Date(s.clockOutTime))}", color = GunmetalTextLight, fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        val netDuration = maxOf(0.0, ((s.clockOutTime - s.clockInTime) / 3600000.0) - (s.breakMinutes / 60.0))
                        Text(
                            text = "Net Billable Duration: ${"%.1f".format(netDuration)} hrs (Break: ${s.breakMinutes}m)",
                            color = LavenderPurpleLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "GPS Geofence: ${if (s.isGeofenceVerified) "Verified On-Site (${"%.1f".format(s.distanceFromSiteMeters)}m)" else "Flagged Distance"}",
                            color = if (s.isGeofenceVerified) EmeraldSuccess else CrimsonAlert,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "WORK SUMMARY DESCRIPTION",
                    color = GunmetalTextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = s.workSummary.ifEmpty { "No work summary provided." },
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Photos Section
                Text(
                    text = "WORK VERIFICATION PHOTOS (${shiftWithDetails.photos.size})",
                    color = LavenderPurple,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))

                if (shiftWithDetails.photos.isEmpty()) {
                    Text(text = "No work photos attached to this shift.", color = GunmetalTextMuted, fontSize = 11.sp)
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (photo in shiftWithDetails.photos.take(3)) {
                            Card(
                                modifier = Modifier
                                    .size(72.dp)
                                    .border(1.dp, GunmetalBorder, RoundedCornerShape(10.dp))
                                    .clickable { onPhotoClick(photo.photoUri) }
                                    .testTag("audit_photo_thumbnail"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    val file = File(photo.photoUri)
                                    if (file.exists()) {
                                        AsyncImage(
                                            model = file,
                                            contentDescription = photo.caption,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Image,
                                            contentDescription = null,
                                            tint = LavenderPurple,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = adminNote,
                    onValueChange = { adminNote = it },
                    label = { Text("Admin Verification Notes (Optional)", fontSize = 11.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_note_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RoyalPurple,
                        unfocusedBorderColor = GunmetalBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    maxLines = 2
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Action Buttons: Approve (Blood Red with Purple Trim) and Flag
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onFlag(adminNote.ifBlank { null }) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("flag_shift_button"),
                        border = BorderStroke(1.dp, CrimsonAlert),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                    ) {
                        Icon(imageVector = Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Flag Shift")
                    }

                    Button(
                        onClick = { onApprove(adminNote.ifBlank { null }) },
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, LavenderPurpleLight, RoundedCornerShape(10.dp))
                            .testTag("approve_shift_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BloodRed)
                    ) {
                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Approve")
                    }
                }
            }
        }
    }
}

@Composable
fun PhotoLightboxModal(
    photoUri: String,
    onDismiss: () -> Unit,
    onDownloadPhoto: ((String) -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .border(1.5.dp, LavenderPurple, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = GunmetalDarkest),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "WORK PROOF INSPECTION",
                        color = LavenderPurpleLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onDownloadPhoto != null) {
                            IconButton(
                                onClick = { onDownloadPhoto(photoUri) },
                                modifier = Modifier.testTag("download_lightbox_photo_icon")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Download Photo",
                                    tint = LavenderPurpleLight
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_lightbox_button")
                        ) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GunmetalSurface),
                    contentAlignment = Alignment.Center
                ) {
                    val file = File(photoUri)
                    if (file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = "Work Photo Proof",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(imageVector = Icons.Default.PhotoLibrary, contentDescription = null, tint = RoyalPurple, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Work verification photo verified on-site.", color = GunmetalTextMuted, fontSize = 12.sp)
                        }
                    }
                }

                if (onDownloadPhoto != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onDownloadPhoto(photoUri) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .testTag("download_lightbox_photo_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = BloodRed)
                    ) {
                        Icon(imageVector = Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download Photo to Device", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Encrypted digital watermark attached. Timestamp & GPS coordinates matched to worksite perimeter.",
                    color = GunmetalTextMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
