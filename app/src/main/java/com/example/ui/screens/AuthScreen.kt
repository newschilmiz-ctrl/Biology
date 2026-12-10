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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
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
    onSwitchToOtpAndSend: () -> Unit,
    onEditOtpEmail: () -> Unit,
    onClearSelectedInstitute: () -> Unit,
    onSelectInstitute: (InstituteMatch) -> Unit,
    onDismissInstitutePicker: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit
) {
    val ext = LocalYouNexColors.current
    val s = LocalStrings.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val emailFocusRequester = remember { FocusRequester() }
    val passwordFocusRequester = remember { FocusRequester() }
    val otpFocusRequester = remember { FocusRequester() }
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.otpSent) {
        if (uiState.otpSent) {
            runCatching { otpFocusRequester.requestFocus() }
        }
    }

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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Top Controls (Language & Theme)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Translate,
                            contentDescription = "Toggle Language",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (s.isHindi) "हिन्दी / EN" else "EN / हिं",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.size(32.dp).testTag("auth_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle Dark Theme",
                            tint = ext.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Compact Branded Header
            Column(
                modifier = Modifier.widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Brush.linearGradient(listOf(HeroNavyStart, HeroBlueEnd))),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_younex_launcher_art_1796890490573),
                        contentDescription = "You Nex Student",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .clip(RoundedCornerShape(11.dp))
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "You Nex Student",
                    style = MaterialTheme.typography.titleLarge,
                    color = ext.textPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = s.authSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(Modifier.height(14.dp))

                // Compact Auth Card
                YouNexCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = 14.dp
                ) {
                    // Compact Segmented Pill Toggle: Password | Email OTP
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (ext.isDark) Color(0xFF0F172A) else Color(0xFFF1F5F9),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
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

                    Spacer(Modifier.height(12.dp))

                    // Inline Error Banner (with optional 1-tap Email OTP fallback CTA)
                    AnimatedVisibility(visible = !uiState.errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = ext.dangerSoft,
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.ErrorOutline,
                                        contentDescription = "Error",
                                        tint = ext.danger,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        text = uiState.errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.danger,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                if (uiState.suggestOtpAction && !uiState.isLoading) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .clickable {
                                                keyboardController?.hide()
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSwitchToOtpAndSend()
                                            }
                                            .testTag("auth_error_switch_otp_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.MarkEmailRead,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (s.isHindi) "Email OTP से लॉगिन करें" else "Login via Email OTP",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Inline Info Banner
                    AnimatedVisibility(visible = !uiState.infoMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = ext.primarySoft,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Info,
                                    contentDescription = "Info",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = uiState.infoMessage.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Selected Institute Chip with 1-tap Change button
                    AnimatedVisibility(visible = uiState.selectedInstitute != null) {
                        val inst = uiState.selectedInstitute
                        if (inst != null) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = ext.secondarySoft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = ext.secondaryAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = inst.coachingName.ifBlank { inst.tenantId },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.secondaryAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = ext.secondaryAccent.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onClearSelectedInstitute() }
                                            .testTag("auth_clear_institute_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = if (s.isHindi) "बदलें" else "Change",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = ext.secondaryAccent,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Change Institute",
                                                tint = ext.secondaryAccent,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Compact Email Input (locked during active OTP with quick Edit button)
                    Text(
                        text = s.emailLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textMuted,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    CompactAuthInputField(
                        value = uiState.email,
                        onValueChange = onEmailChanged,
                        placeholder = "student@example.com",
                        leadingIcon = Icons.Rounded.Email,
                        readOnly = uiState.otpSent,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = if (uiState.mode == AuthMode.PASSWORD) ImeAction.Next else ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { passwordFocusRequester.requestFocus() },
                            onDone = {
                                keyboardController?.hide()
                                if (uiState.mode == AuthMode.EMAIL_OTP && !uiState.otpSent) {
                                    onSendOtp()
                                } else if (uiState.mode == AuthMode.PASSWORD) {
                                    passwordFocusRequester.requestFocus()
                                }
                            }
                        ),
                        trailingContent = if (uiState.otpSent) {
                            {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = ext.primarySoft,
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable {
                                            onEditOtpEmail()
                                            runCatching { emailFocusRequester.requestFocus() }
                                        }
                                        .testTag("auth_edit_otp_email_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Edit Email",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = if (s.isHindi) "बदलें" else "Edit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else null,
                        inputModifier = Modifier
                            .focusRequester(emailFocusRequester)
                            .autofill(
                                autofillTypes = listOf(AutofillType.EmailAddress),
                                onFill = { filled -> if (!uiState.otpSent) onEmailChanged(filled) }
                            ),
                        modifier = Modifier.testTag("auth_email_input")
                    )

                    Spacer(Modifier.height(10.dp))

                    if (uiState.mode == AuthMode.PASSWORD) {
                        Text(
                            text = s.passwordLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textMuted,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                        CompactAuthInputField(
                            value = uiState.password,
                            onValueChange = onPasswordChanged,
                            placeholder = "••••••••",
                            leadingIcon = Icons.Rounded.Lock,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    keyboardController?.hide()
                                    onSignInPassword()
                                }
                            ),
                            trailingContent = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.size(34.dp).testTag("auth_password_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (passwordVisible) "Hide Password" else "Show Password",
                                        tint = ext.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            inputModifier = Modifier
                                .focusRequester(passwordFocusRequester)
                                .autofill(
                                    autofillTypes = listOf(AutofillType.Password),
                                    onFill = onPasswordChanged
                                ),
                            modifier = Modifier.testTag("auth_password_input")
                        )

                        Spacer(Modifier.height(14.dp))

                        Button(
                            onClick = {
                                keyboardController?.hide()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSignInPassword()
                            },
                            enabled = !uiState.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("auth_sign_in_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Text(s.signInBtn, style = MaterialTheme.typography.labelLarge, color = Color.White)
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            onClick = onForgotPassword,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .height(34.dp)
                                .testTag("auth_forgot_password_button")
                        ) {
                            Text(
                                text = s.forgotSetPassword,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        // Compact Email OTP Mode
                        AnimatedVisibility(visible = uiState.otpSent) {
                            Column {
                                Text(
                                    text = if (s.isHindi) "6-अंकीय OTP कोड दर्ज करें" else "Enter 6-Digit Verification Code",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(6.dp))
                                SixDigitOtpBoxes(
                                    otp = uiState.otpCode,
                                    onOtpChanged = onOtpChanged,
                                    focusRequester = otpFocusRequester,
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            keyboardController?.hide()
                                            if (uiState.otpCode.length == 6) onVerifyOtp()
                                        }
                                    )
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (uiState.otpResendSeconds > 0) {
                                            if (s.isHindi) "${uiState.otpResendSeconds}s में पुनः भेजें"
                                            else "Resend in ${uiState.otpResendSeconds}s"
                                        } else {
                                            if (s.isHindi) "OTP नहीं मिला?" else "Didn't receive OTP?"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textMuted
                                    )
                                    TextButton(
                                        onClick = onSendOtp,
                                        enabled = uiState.otpResendSeconds == 0 && !uiState.isLoading,
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        modifier = Modifier.height(30.dp).testTag("auth_resend_otp_button")
                                    ) {
                                        Text(
                                            text = s.resendOtp,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        Button(
                            onClick = {
                                keyboardController?.hide()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (uiState.otpSent) onVerifyOtp() else onSendOtp()
                            },
                            enabled = !uiState.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("auth_otp_primary_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    text = if (uiState.otpSent) s.verifyOtpBtn else s.sendOtpBtn,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Powered by You Nex EdTech • Secure Student Portal",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textMuted
                )
            }
        }
    }

    // Compact Multi-Institute Bottom Sheet Picker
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
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = s.selectInstituteTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = ext.textPrimary
                )
                Text(
                    text = s.selectInstituteSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textMuted
                )
                uiState.instituteChoices.forEach { match ->
                    YouNexCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("institute_choice_${match.tenantId}"),
                        onClick = { onSelectInstitute(match) },
                        contentPadding = 10.dp
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (match.logoUrl.startsWith("http")) {
                                AsyncImage(
                                    model = match.logoUrl,
                                    contentDescription = match.coachingName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(ext.primarySoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = match.coachingName.ifBlank { match.tenantId },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val details = listOf(match.city, match.batch)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                if (details.isNotBlank()) {
                                    Text(
                                        text = details,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textMuted
                                    )
                                }
                            }
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Select",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactAuthInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    readOnly: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingContent: (@Composable () -> Unit)? = null,
    inputModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    val ext = LocalYouNexColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (readOnly) {
            if (ext.isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9)
        } else {
            if (ext.isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
        },
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = if (trailingContent != null) 4.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = ext.textMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = ext.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    readOnly = readOnly,
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        color = if (readOnly) ext.textMuted else ext.textPrimary,
                        fontSize = 13.5.sp
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = inputModifier.fillMaxWidth()
                )
            }
            if (trailingContent != null) {
                trailingContent()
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
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) ext.cardSurface else Color.Transparent,
        shadowElevation = if (selected && !ext.isDark) 1.dp else 0.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else ext.textMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SixDigitOtpBoxes(
    otp: String,
    onOtpChanged: (String) -> Unit,
    focusRequester: FocusRequester,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val ext = LocalYouNexColors.current
    var isFieldFocused by remember { mutableStateOf(false) }

    BasicTextField(
        value = otp,
        onValueChange = { onOtpChanged(it.filter { ch -> ch.isDigit() }.take(6)) },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done
        ),
        keyboardActions = keyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { isFieldFocused = it.isFocused }
            .testTag("auth_otp_boxes"),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(6) { idx ->
                    val char = otp.getOrNull(idx)?.toString().orEmpty()
                    val isActiveBox = isFieldFocused && (otp.length == idx || (otp.length == 6 && idx == 5))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (char.isNotEmpty()) ext.primarySoft else ext.cardSurface)
                            .border(
                                width = if (isActiveBox) 2.dp else 1.dp,
                                color = if (isActiveBox || char.isNotEmpty()) MaterialTheme.colorScheme.primary else ext.cardBorder,
                                shape = RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = char,
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.textPrimary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    )
}

@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.autofill(
    autofillTypes: List<AutofillType>,
    onFill: (String) -> Unit
): Modifier = composed {
    val currentOnFill by rememberUpdatedState(onFill)
    val autofill = LocalAutofill.current
    val autofillNode = remember(autofillTypes) {
        AutofillNode(
            onFill = { currentOnFill(it) },
            autofillTypes = autofillTypes
        )
    }
    val autofillTree = LocalAutofillTree.current
    LaunchedEffect(autofillNode) {
        autofillTree += autofillNode
    }
    this
        .onGloballyPositioned { coordinates ->
            autofillNode.boundingBox = coordinates.boundsInWindow()
        }
        .onFocusChanged { focusState ->
            autofill?.run {
                if (focusState.isFocused) {
                    requestAutofillForNode(autofillNode)
                } else {
                    cancelAutofillForNode(autofillNode)
                }
            }
        }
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
    val keyboardController = LocalSoftwareKeyboardController.current
    val confirmFocusRequester = remember { FocusRequester() }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var showNewPass by remember { mutableStateOf(false) }
    var showConfirmPass by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    fun submit() {
        keyboardController?.hide()
        when {
            newPass.length < 6 -> localError = if (s.isHindi) {
                "पासवर्ड कम से कम 6 अक्षरों का होना चाहिए।"
            } else {
                "Password must be at least 6 characters."
            }
            newPass != confirmPass -> localError = if (s.isHindi) {
                "दोनों पासवर्ड मेल नहीं खा रहे हैं।"
            } else {
                "Passwords do not match."
            }
            else -> onSavePassword(newPass)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ext.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(s.setPasswordTitle, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
            Text(s.setPasswordSubtitle, style = MaterialTheme.typography.bodySmall, color = ext.textMuted)

            if (!localError.isNullOrBlank()) {
                Text(localError!!, style = MaterialTheme.typography.labelSmall, color = ext.danger)
            }

            OutlinedTextField(
                value = newPass,
                onValueChange = { newPass = it; localError = null },
                label = { Text(if (s.isHindi) "नया पासवर्ड (6+ अक्षर)" else "New Password (6+ chars)") },
                visualTransformation = if (showNewPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showNewPass = !showNewPass }) {
                        Icon(
                            imageVector = if (showNewPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showNewPass) "Hide Password" else "Show Password",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { confirmFocusRequester.requestFocus() }
                ),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("set_password_input")
            )
            OutlinedTextField(
                value = confirmPass,
                onValueChange = { confirmPass = it; localError = null },
                label = { Text(if (s.isHindi) "पासवर्ड की पुष्टि करें" else "Confirm Password") },
                visualTransformation = if (showConfirmPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showConfirmPass = !showConfirmPass }) {
                        Icon(
                            imageVector = if (showConfirmPass) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showConfirmPass) "Hide Password" else "Show Password",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { submit() }
                ),
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(confirmFocusRequester)
                    .testTag("confirm_password_input")
            )

            Button(
                onClick = { submit() },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().height(44.dp).testTag("save_password_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text(s.savePasswordBtn, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
