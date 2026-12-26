package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.data.entity.InviteTokenEntity
import com.example.data.entity.UserAccountEntity
import com.example.ui.theme.*
import com.google.firebase.auth.FirebaseUser

@Composable
fun JoinWithInviteScreen(
    initialCode: String = "",
    onValidateCode: (String, (InviteTokenEntity?, String?) -> Unit) -> Unit,
    onRegister: (String, String, FirebaseUser, (Result<UserAccountEntity>) -> Unit) -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var codeInput by remember { mutableStateOf(initialCode) }
    var isValidating by remember { mutableStateOf(false) }
    var validatedInvite by remember { mutableStateOf<InviteTokenEntity?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var fullName by remember { mutableStateOf("") }
    var registrationError by remember { mutableStateOf<String?>(null) }
    var isRegistering by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    // Auto-validate if pre-filled via deep link
    LaunchedEffect(initialCode) {
        val cleanInitial = initialCode.trim().uppercase()
        if (cleanInitial.isNotBlank()) {
            isValidating = true
            validationError = null
            onValidateCode(cleanInitial) { invite, err ->
                isValidating = false
                if (invite != null) {
                    validatedInvite = invite
                    fullName = invite.targetName
                    validationError = null
                } else {
                    validationError = err ?: "Invalid invite code. Please check with your administrator."
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GunmetalDarkest)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Bar with Back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackToLogin,
                    modifier = Modifier.testTag("back_to_login_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Login",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "JOIN VIA INVITATION",
                        color = LavenderPurpleLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "Activate Your Account",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Step 1: Code Input & Verification Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.2.dp,
                        if (validatedInvite != null) EmeraldSuccess else GunmetalBorder,
                        RoundedCornerShape(16.dp)
                    ),
                colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (validatedInvite != null) EmeraldSuccess.copy(alpha = 0.2f) else RoyalPurple.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (validatedInvite != null) Icons.Default.CheckCircle else Icons.Default.VpnKey,
                                contentDescription = null,
                                tint = if (validatedInvite != null) EmeraldSuccess else LavenderPurpleLight,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "STEP 1: ENTER INVITATION CODE",
                                color = if (validatedInvite != null) EmeraldSuccess else LavenderPurpleLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "Enter the unique code from your administrator.",
                                color = GunmetalTextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { raw ->
                                // Clean up pasted codes or links: extract code if link was pasted
                                val cleaned = if (raw.contains("code=")) {
                                    raw.substringAfter("code=").substringBefore("&").substringBefore(" ").trim().uppercase()
                                } else if (raw.contains("shifttrack://invite?code=")) {
                                    raw.substringAfter("shifttrack://invite?code=").trim().uppercase()
                                } else {
                                    raw.trim().uppercase()
                                }
                                codeInput = cleaned
                                validatedInvite = null
                                validationError = null
                            },
                            label = { Text("Invite Code") },
                            placeholder = { Text("e.g. CLI-8492 or EMP-1234") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("invite_code_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RoyalPurple,
                                unfocusedBorderColor = GunmetalBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            singleLine = true
                        )

                        Button(
                            onClick = {
                                val cleanToVerify = codeInput.trim().uppercase()
                                if (cleanToVerify.isNotBlank()) {
                                    isValidating = true
                                    validationError = null
                                    onValidateCode(cleanToVerify) { invite, err ->
                                        isValidating = false
                                        if (invite != null) {
                                            validatedInvite = invite
                                            fullName = invite.targetName
                                            validationError = null
                                        } else {
                                            validationError = err ?: "Invalid invite code. Please check with your administrator."
                                        }
                                    }
                                }
                            },
                            enabled = codeInput.isNotBlank() && !isValidating,
                            colors = ButtonDefaults.buttonColors(containerColor = BloodRed),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("validate_invite_btn")
                        ) {
                            if (isValidating) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp))
                            } else {
                                Text("Verify", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }

                    if (validationError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = validationError!!,
                            color = CrimsonAlert,
                            fontSize = 12.sp
                        )
                    }

                    if (validatedInvite != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = EmeraldSuccess.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                val isClient = validatedInvite!!.role.equals("CLIENT", ignoreCase = true)
                                Text(
                                    text = if (isClient) "✓ VERIFIED CLIENT PORTAL INVITATION" else "✓ VERIFIED EMPLOYEE INVITATION",
                                    color = EmeraldSuccess,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isClient) {
                                        "Company Profile: ${validatedInvite!!.targetName}\nInvited email: ${validatedInvite!!.targetEmail}\nAccess is limited to this client's workspace."
                                    } else {
                                        "Team Member: ${validatedInvite!!.targetName}\nInvited email: ${validatedInvite!!.targetEmail}\nSign in with this verified Google account to join the workspace."
                                    },
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // Step 2: Link the invitation to the invited Firebase account.
            if (validatedInvite != null) {
                val invite = validatedInvite!!
                val isClient = invite.role.equals("CLIENT", ignoreCase = true)

                Spacer(modifier = Modifier.height(16.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.2.dp, RoyalPurple, RoundedCornerShape(16.dp)),
                    colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "STEP 2: SECURELY JOIN THE WORKSPACE",
                            color = LavenderPurpleLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = if (isClient) {
                                "Your Google account email must match ${invite.targetEmail}."
                            } else {
                                "Use the invited Google account for ${invite.targetEmail}."
                            },
                            color = GunmetalTextMuted,
                            fontSize = 11.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text(if (isClient) "Representative Name *" else "Full Name *") },
                            leadingIcon = {
                                Icon(Icons.Default.Badge, contentDescription = null, tint = LavenderPurple)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("register_fullname_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RoyalPurple,
                                unfocusedBorderColor = GunmetalBorder,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        if (registrationError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = registrationError!!,
                                color = CrimsonAlert,
                                fontSize = 12.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        GoogleSignInButton(
                            onAuthSuccess = { firebaseUser ->
                                if (fullName.isBlank()) {
                                    registrationError = "Please enter your name."
                                } else {
                                    isRegistering = true
                                    registrationError = null
                                    onRegister(invite.inviteCode, fullName.trim(), firebaseUser) { result ->
                                        isRegistering = false
                                        result.onFailure { ex ->
                                            registrationError = ex.localizedMessage ?: "Registration failed"
                                        }
                                    }
                                }
                            },
                            onAuthError = { message ->
                                registrationError = message
                                isRegistering = false
                            },
                            label = if (isClient) "Join Client Workspace" else "Join Employee Workspace",
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("complete_registration_btn")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            TextButton(
                onClick = onBackToLogin,
                modifier = Modifier.testTag("cancel_invite_btn")
            ) {
                Text("Return to Standard Sign In", color = LavenderPurpleLight, fontSize = 13.sp)
            }
        }
    }
}
