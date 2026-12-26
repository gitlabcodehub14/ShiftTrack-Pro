package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*

@Composable
fun AdminSetupWizardScreen(
    onCompleteSetup: (
        displayName: String,
        username: String,
        password: String,
        email: String,
        phone: String,
        companyName: String
    ) -> Unit,
    onCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var companyName by remember { mutableStateOf("") }
    var adminName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()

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
            // Featured Graphic Hero Banner
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.5.dp, RoyalPurple.copy(alpha = 0.8f), RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = GunmetalSurface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.app_banner),
                    contentDescription = "ShiftTrack Pro Featured Graphic",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.7f)
                        .clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "CLEAN SLATE INITIALIZATION",
                color = LavenderPurple,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Text(
                text = "First-Time Admin Account Setup",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Configure your executive credentials to manage employees, worksites, and clients.",
                color = GunmetalTextLight,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                lineHeight = 16.sp
            )

            // Setup Form Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, BloodRed, RoundedCornerShape(16.dp)),
                colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = "ENTERPRISE & ADMIN CREDENTIALS",
                        color = BloodRedLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it; validationError = null },
                        label = { Text("Company / Organization Name *") },
                        placeholder = { Text("e.g. Apex Operations Group") },
                        leadingIcon = {
                            Icon(Icons.Default.Business, contentDescription = null, tint = LavenderPurple)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_company_name"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BloodRed,
                            unfocusedBorderColor = GunmetalBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = adminName,
                        onValueChange = { adminName = it; validationError = null },
                        label = { Text("Admin Full Name *") },
                        placeholder = { Text("e.g. Michael Purvis") },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null, tint = LavenderPurple)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_admin_name"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BloodRed,
                            unfocusedBorderColor = GunmetalBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; validationError = null },
                        label = { Text("Admin Login Username *") },
                        placeholder = { Text("e.g. admin") },
                        leadingIcon = {
                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = LavenderPurple)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_admin_username"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BloodRed,
                            unfocusedBorderColor = GunmetalBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; validationError = null },
                        label = { Text("Admin Login Password *") },
                        placeholder = { Text("Create master password") },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = LavenderPurple)
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null,
                                    tint = GunmetalTextMuted
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_admin_password"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BloodRed,
                            unfocusedBorderColor = GunmetalBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Admin Contact Email") },
                        placeholder = { Text("admin@yourcompany.com") },
                        leadingIcon = {
                            Icon(Icons.Default.Email, contentDescription = null, tint = LavenderPurple)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_admin_email"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BloodRed,
                            unfocusedBorderColor = GunmetalBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Admin Phone Number") },
                        placeholder = { Text("(555) 123-4567") },
                        leadingIcon = {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = LavenderPurple)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_admin_phone"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BloodRed,
                            unfocusedBorderColor = GunmetalBorder,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true
                    )

                    if (validationError != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = validationError!!,
                            color = CrimsonAlert,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            if (companyName.isBlank() || adminName.isBlank() || username.isBlank() || password.isBlank()) {
                                validationError = "Please fill in Company Name, Admin Full Name, Username, and Password."
                            } else {
                                onCompleteSetup(
                                    adminName.trim(),
                                    username.trim(),
                                    password.trim(),
                                    email.trim(),
                                    phone.trim(),
                                    companyName.trim()
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("setup_complete_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = BloodRed),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Initialize App & Launch Dashboard",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    if (onCancel != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("setup_cancel_button"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = GunmetalTextLight)
                        ) {
                            Text("Cancel & Return to Sign In", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
