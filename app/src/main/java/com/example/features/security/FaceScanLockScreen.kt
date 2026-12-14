package com.example.features.security

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.CommandCenterViewModel
import com.example.core.design.AiBrainHologram
import com.example.core.design.CommandCenterBackground
import com.example.core.design.HolographicPanel
import com.example.core.design.LocalAiInfinityColors
import com.example.core.design.StatusPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceScanLockScreen(
    viewModel: CommandCenterViewModel,
    modifier: Modifier = Modifier
) {
    val colors = LocalAiInfinityColors.current
    val context = LocalContext.current
    val activity = remember(context) { context.findFragmentActivity() }
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    val allowedAuthenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.BIOMETRIC_WEAK or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL

    val biometricManager = remember(context) { BiometricManager.from(context) }
    var biometricStatus by remember {
        mutableStateOf(biometricManager.canAuthenticate(allowedAuthenticators))
    }

    var isScanning by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var autoTriggered by remember { mutableStateOf(false) }

    var fullNameInput by remember(prefs.userName) { mutableStateOf(prefs.userName) }
    var mobileInput by remember(prefs.userMobileNumber) { mutableStateOf(prefs.userMobileNumber) }
    var dobInput by remember(prefs.userDateOfBirth) { mutableStateOf(prefs.userDateOfBirth) }
    var showDatePicker by remember { mutableStateOf(false) }

    fun launchBiometricFaceScan() {
        val host = activity ?: run {
            statusMessage = "Biometric prompt host unavailable."
            return
        }
        biometricStatus = biometricManager.canAuthenticate(allowedAuthenticators)
        if (biometricStatus != BiometricManager.BIOMETRIC_SUCCESS) {
            statusMessage = "Face Unlock not enrolled on device. Enter your details below to open."
            return
        }

        isScanning = true
        statusMessage = "Scanning face / biometric identity..."
        val executor = ContextCompat.getMainExecutor(host)
        val prompt = BiometricPrompt(
            host,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isScanning = false
                    val typeLabel = when (result.authenticationType) {
                        BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC -> "System Face / Biometric"
                        BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL -> "Device Credential"
                        else -> "Verified Identity"
                    }
                    viewModel.completeMediaAccessAndOpen(typeLabel)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    isScanning = false
                    statusMessage = if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    ) {
                        "Scan canceled. Enter your details below to open."
                    } else {
                        errString.toString()
                    }
                }

                override fun onAuthenticationFailed() {
                    statusMessage = "Face not recognized. Try again or enter details below."
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("AI Infinity Identity")
            .setSubtitle("Face Scan Unlock")
            .setDescription("Verify to enter your AI Brain Command Center.")
            .setAllowedAuthenticators(allowedAuthenticators)
            .setConfirmationRequired(false)
            .build()

        prompt.authenticate(promptInfo)
    }

    LaunchedEffect(prefs.faceLockEnabled, prefs.autoTriggerFaceScan, biometricStatus) {
        if (!autoTriggered && prefs.faceLockEnabled && prefs.autoTriggerFaceScan &&
            biometricStatus == BiometricManager.BIOMETRIC_SUCCESS
        ) {
            autoTriggered = true
            launchBiometricFaceScan()
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            dobInput = sdf.format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    CommandCenterBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 500.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                StatusPill(
                    label = "AI BRAIN COMMAND GATE",
                    color = colors.cyberCyan
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "AI INFINITY",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.softWhite,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Enter Your Details to Open Assistant",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.cyberCyan,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Holographic AI Brain Core
                Box(
                    modifier = Modifier.size(204.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AiBrainHologram(
                        size = 184.dp,
                        animationIntensity = prefs.animationIntensity,
                        isProcessing = isScanning,
                        coreLabel = if (isScanning) "SCANNING" else "AI CORE",
                        statusSubLabel = "VOICE ASSISTANT"
                    )

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cornerLen = 22.dp.toPx()
                        val stroke = 2.5.dp.toPx()
                        val pad = 8.dp.toPx()
                        val reticleColor = if (isScanning) colors.goldenCircuit else colors.cyberCyan
                        drawLine(reticleColor, Offset(pad, pad), Offset(pad + cornerLen, pad), stroke, StrokeCap.Round)
                        drawLine(reticleColor, Offset(pad, pad), Offset(pad, pad + cornerLen), stroke, StrokeCap.Round)
                        drawLine(reticleColor, Offset(size.width - pad, pad), Offset(size.width - pad - cornerLen, pad), stroke, StrokeCap.Round)
                        drawLine(reticleColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + cornerLen), stroke, StrokeCap.Round)
                        drawLine(reticleColor, Offset(pad, size.height - pad), Offset(pad + cornerLen, size.height - pad), stroke, StrokeCap.Round)
                        drawLine(reticleColor, Offset(pad, size.height - pad), Offset(pad, size.height - pad - cornerLen), stroke, StrokeCap.Round)
                        drawLine(reticleColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - cornerLen, size.height - pad), stroke, StrokeCap.Round)
                        drawLine(reticleColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - cornerLen), stroke, StrokeCap.Round)
                        drawOval(
                            color = colors.electricViolet.copy(alpha = 0.35f),
                            topLeft = Offset(size.width * 0.27f, size.height * 0.16f),
                            size = Size(size.width * 0.46f, size.height * 0.54f),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // NAME, MOBILE NUMBER & DATE OF BIRTH (NO CODE / NO CAMERA OR MIC ON INTERFACE)
                HolographicPanel(
                    accentColor = colors.electricViolet,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Personal Profile Details",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.softWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Enter your name, mobile number, and date of birth to open AI Infinity. Camera & Microphone controls are available inside Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = fullNameInput,
                        onValueChange = { fullNameInput = it },
                        label = { Text("Full Name") },
                        placeholder = { Text("Enter your name") },
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = mobileInput,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() || it == '+' }
                            if (filtered.length <= 15) {
                                mobileInput = filtered
                            }
                        },
                        label = { Text("Mobile Number") },
                        placeholder = { Text("e.g. 9876543210") },
                        leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_mobile_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = dobInput,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() || it == '/' || it == '-' }
                            if (filtered.length <= 10) {
                                dobInput = filtered
                            }
                        },
                        label = { Text("Date of Birth (DD/MM/YYYY)") },
                        placeholder = { Text("DD/MM/YYYY") },
                        leadingIcon = { Icon(Icons.Outlined.CalendarMonth, contentDescription = null) },
                        trailingIcon = {
                            IconButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.testTag("dob_picker_button")
                            ) {
                                Icon(Icons.Outlined.CalendarMonth, contentDescription = "Pick Date of Birth")
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_dob_input")
                    )

                    if (statusMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        StatusPill(
                            label = statusMessage!!,
                            color = colors.goldenCircuit,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            val trimmedName = fullNameInput.trim()
                            val digits = mobileInput.filter(Char::isDigit)
                            val trimmedDob = dobInput.trim()
                            when {
                                trimmedName.length < 2 -> {
                                    statusMessage = "Please enter your full name."
                                }
                                digits.length < 7 -> {
                                    statusMessage = "Please enter a valid mobile number (at least 7 digits)."
                                }
                                trimmedDob.length < 6 -> {
                                    statusMessage = "Please enter or select your date of birth."
                                }
                                else -> {
                                    statusMessage = null
                                    viewModel.saveUserProfileAndOpen(trimmedName, mobileInput.trim(), trimmedDob)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.cyberCyan,
                            contentColor = colors.primaryBg
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("open_app_with_details_button")
                    ) {
                        Icon(Icons.Outlined.LockOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open App")
                    }

                    if (biometricStatus == BiometricManager.BIOMETRIC_SUCCESS) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { launchBiometricFaceScan() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("scan_face_unlock_button")
                        ) {
                            Icon(Icons.Outlined.Face, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan Face to Open App")
                        }
                    }
                }
            }
        }
    }
}
