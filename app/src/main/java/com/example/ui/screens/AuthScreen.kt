package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.InstituteMatch
import com.example.ui.components.YouNexCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.HeroBlueEnd
import com.example.ui.theme.HeroNavyStart
import com.example.ui.theme.LocalYouNexColors
import com.example.viewmodel.AuthMode
import com.example.viewmodel.AuthUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    uiState: AuthUiState,
    isDarkTheme: Boolean,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onOtpChanged: (String) -> Unit,
    onModeChanged: (AuthMode) -> Unit,
    onSignInPassword: () -> Unit,
    onSendOtp: () -> Unit,
    onVerifyOtp: () -> Unit,
    onForgotPassword: () -> Unit,
    onSelectInstitute: (InstituteMatch) -> Unit,
    onDismissInstitutePicker: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    var passwordVisible by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Controls (Language & Theme)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleLanguage()
                        }
                        .testTag("auth_language_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Translate,
                            contentDescription = "Toggle Language",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (s.isHindi) "हिन्दी / EN" else "EN / हिं",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.size(40.dp).testTag("auth_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Dark Theme",
                            tint = ext.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Branded Header
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(HeroNavyStart, HeroBlueEnd))),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_younex_launcher_art_1796890490573),
                        contentDescription = "You Nex Student",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "You Nex Student",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ext.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = s.authSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(Modifier.height(24.dp))

                // Main Auth Card
                YouNexCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = 20.dp
                ) {
                    // Segmented Pill Toggle: Password | Email OTP
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (ext.isDark) Color(0xFF0F172A) else Color(0xFFF1F5F9),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AuthSegmentPill(
                                label = s.tabPassword,
                                selected = uiState.mode == AuthMode.PASSWORD,
                                onClick = { onModeChanged(AuthMode.PASSWORD) },
                                modifier = Modifier.weight(1f).testTag("auth_mode_password")
                            )
                            AuthSegmentPill(
                                label = s.tabEmailOtp,
                                selected = uiState.mode == AuthMode.EMAIL_OTP,
                                onClick = { onModeChanged(AuthMode.EMAIL_OTP) },
                                modifier = Modifier.weight(1f).testTag("auth_mode_otp")
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // Inline Error Banner
                    AnimatedVisibility(visible = !uiState.errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.dangerSoft,
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = ext.danger,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = uiState.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.danger,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Inline Info Banner
                    AnimatedVisibility(visible = !uiState.infoMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.primarySoft,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Info,
                                    contentDescription = "Info",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = uiState.infoMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Selected Institute Chip (if multi-institute chosen)
                    AnimatedVisibility(visible = uiState.selectedInstitute != null) {
                        val inst = uiState.selectedInstitute
                        if (inst != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.secondarySoft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = ext.secondaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = inst.coachingName.ifBlank { inst.tenantId },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ext.secondaryAccent
                                    )
                                }
                            }
                        }
                    }

                    // Email Input
                    OutlinedTextField(
                        value = uiState.email,
                        onValueChange = onEmailChanged,
                        label = { Text(s.emailLabel) },
                        placeholder = { Text("student@example.com") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Email, contentDescription = null)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = if (uiState.mode == AuthMode.PASSWORD) ImeAction.Next else ImeAction.Done
                        ),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = ext.cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_email_input")
                    )

                    Spacer(Modifier.height(14.dp))

                    if (uiState.mode == AuthMode.PASSWORD) {
                        OutlinedTextField(
                            value = uiState.password,
                            onValueChange = onPasswordChanged,
                            label = { Text(s.passwordLabel) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Lock, contentDescription = null)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.testTag("auth_password_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (passwordVisible) "Hide Password" else "Show Password"
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = ext.cardBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_input")
                        )

                        Spacer(Modifier.height(20.dp))

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSignInPassword()
                            },
                            enabled = !uiState.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_sign_in_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = Color.White
                                )
                            } else {
                                Text(s.signInBtn, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        TextButton(
                            onClick = onForgotPassword,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .testTag("auth_forgot_password_button")
                        ) {
                            Text(
                                text = s.forgotSetPassword,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        // Email OTP Mode
                        AnimatedVisibility(visible = uiState.otpSent) {
                            Column {
                                Text(
                                    text = if (s.isHindi) "6-अंकीय OTP कोड दर्ज करें" else "Enter 6-Digit Verification Code",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ext.textPrimary
                                )
                                Spacer(Modifier.height(10.dp))
                                SixDigitOtpBoxes(
                                    otp = uiState.otpCode,
                                    onOtpChanged = onOtpChanged
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (uiState.otpResendSeconds > 0) {
                                            if (s.isHindi) "${uiState.otpResendSeconds}s में पुनः भेजें"
                                            else "Resend available in ${uiState.otpResendSeconds}s"
                                        } else {
                                            if (s.isHindi) "OTP नहीं मिला?" else "Didn't receive OTP?"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textMuted
                                    )
                                    TextButton(
                                        onClick = onSendOtp,
                                        enabled = uiState.otpResendSeconds == 0 && !uiState.isLoading,
                                        modifier = Modifier.testTag("auth_resend_otp_button")
                                    ) {
                                        Text(
                                            text = s.resendOtp,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (uiState.otpSent) onVerifyOtp() else onSendOtp()
                            },
                            enabled = !uiState.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("auth_otp_primary_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp,
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    text = if (uiState.otpSent) s.verifyOtpBtn else s.sendOtpBtn,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))
                Text(
                    text = "Powered by You Nex EdTech • Secure Student Portal",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted
                )
            }
        }
    }

    // Multi-Institute Bottom Sheet Picker
    if (uiState.instituteChoices.isNotEmpty()) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissInstitutePicker,
            sheetState = sheetState,
            containerColor = ext.cardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = s.selectInstituteTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ext.textPrimary
                )
                Text(
                    text = s.selectInstituteSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textMuted
                )
                Spacer(Modifier.height(4.dp))
                uiState.instituteChoices.forEach { match ->
                    YouNexCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("institute_choice_${match.tenantId}"),
                        onClick = { onSelectInstitute(match) },
                        contentPadding = 14.dp
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (match.logoUrl.startsWith("http")) {
                                AsyncImage(
                                    model = match.logoUrl,
                                    contentDescription = match.coachingName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ext.primarySoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = match.coachingName.ifBlank { match.tenantId },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.textPrimary
                                )
                                val details = listOf(match.city, match.batch)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                if (details.isNotBlank()) {
                                    Text(
                                        text = details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textMuted
                                    )
                                }
                            }
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Select",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthSegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) ext.cardSurface else Color.Transparent,
        shadowElevation = if (selected && !ext.isDark) 2.dp else 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else ext.textMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SixDigitOtpBoxes(
    otp: String,
    onOtpChanged: (String) -> Unit
) {
    val ext = LocalYouNexColors.current
    BasicTextField(
        value = otp,
        onValueChange = { onOtpChanged(it.filter { ch -> ch.isDigit() }.take(6)) },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_otp_boxes"),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(6) { idx ->
                    val char = otp.getOrNull(idx)?.toString().orEmpty()
                    val isFocused = otp.length == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (char.isNotEmpty()) ext.primarySoft else ext.cardSurface)
                            .border(
                                width = if (isFocused) 2.dp else 1.dp,
                                color = if (isFocused || char.isNotEmpty()) MaterialTheme.colorScheme.primary else ext.cardBorder,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = char,
                            style = MaterialTheme.typography.headlineSmall,
                            color = ext.textPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetPasswordBottomSheet(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSavePassword: (String) -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ext.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(s.setPasswordTitle, style = MaterialTheme.typography.headlineSmall, color = ext.textPrimary)
            Text(s.setPasswordSubtitle, style = MaterialTheme.typography.bodyMedium, color = ext.textMuted)

            if (!localError.isNullOrBlank()) {
                Text(localError!!, style = MaterialTheme.typography.bodySmall, color = ext.danger)
            }

            OutlinedTextField(
                value = newPass,
                onValueChange = { newPass = it; localError = null },
                label = { Text(if (s.isHindi) "नया पासवर्ड (6+ अक्षर)" else "New Password (6+ chars)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("set_password_input")
            )
            OutlinedTextField(
                value = confirmPass,
                onValueChange = { confirmPass = it; localError = null },
                label = { Text(if (s.isHindi) "पासवर्ड की पुष्टि करें" else "Confirm Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("confirm_password_input")
            )

            Button(
                onClick = {
                    when {
                        newPass.length < 6 -> localError = "Password must be at least 6 characters."
                        newPass != confirmPass -> localError = "Passwords do not match."
                        else -> onSavePassword(newPass)
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_password_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text(s.savePasswordBtn, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
