package com.example.ui.shell

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import java.io.ByteArrayOutputStream

/**
 * Safely reads a backup file from a [Uri] with a strict upper bound in bytes
 * to prevent OOM DoS from oversized external documents.
 */
fun readBoundedUtf8Text(
    context: Context,
    uri: Uri,
    maxBytes: Long,
): String {
    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
        if (afd.length > maxBytes) {
            error(context.getString(R.string.backup_file_too_large))
        }
    }
    val input = context.contentResolver.openInputStream(uri)
        ?: error(context.getString(R.string.backup_file_unreadable))
    input.use { stream ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                error(context.getString(R.string.backup_file_too_large))
            }
            out.write(buf, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }
}

@Composable
fun LoadingProtectionOverlay() {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("loading_protection_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = stringResource(R.string.security_loading_cd),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(14.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp,
            )
        }
    }
}

@Composable
fun RecentsPrivacyCurtain(appName: String = "VadePlan") {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("recents_privacy_curtain"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = stringResource(R.string.security_privacy_shield_cd),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = appName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.security_privacy_curtain_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun BiometricLockOverlay(
    appName: String = "VadePlan",
    errorMessage: String?,
    cooldownSeconds: Int,
    autoPrompt: Boolean = true,
    onAuthenticate: () -> Unit,
) {
    LaunchedEffect(autoPrompt) {
        if (autoPrompt && cooldownSeconds == 0) {
            onAuthenticate()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("biometric_lock_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = stringResource(R.string.security_app_locked_cd),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = appName,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.security_biometric_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("biometric_error_text"),
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onAuthenticate,
                enabled = cooldownSeconds <= 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 280.dp)
                    .height(52.dp)
                    .testTag("biometric_unlock_btn"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(
                    imageVector = Icons.Filled.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (cooldownSeconds > 0) {
                        stringResource(R.string.security_unlock_cooldown, cooldownSeconds)
                    } else {
                        stringResource(R.string.security_unlock_button)
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaydayPickerDialog(
    currentPayday: Int,
    hasCustomOverride: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int?) -> Unit,
) {
    var dayInputText by rememberSaveable {
        mutableStateOf(currentPayday.coerceIn(1, 31).toString())
    }
    val parsedDay = dayInputText.toIntOrNull()?.takeIf { it in 1..31 }
    val isInputError = dayInputText.isNotEmpty() && parsedDay == null
    val popularDays = listOf(1, 5, 10, 15, 20, 25, 28, 30)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.payday_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.payday_dialog_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    popularDays.forEach { day ->
                        FilterChip(
                            selected = parsedDay == day,
                            onClick = { dayInputText = day.toString() },
                            label = { Text(stringResource(R.string.payday_chip_label, day)) },
                            modifier = Modifier.testTag("payday_chip_$day"),
                        )
                    }
                }
                OutlinedTextField(
                    value = dayInputText,
                    onValueChange = { raw ->
                        dayInputText = raw.filter { it.isDigit() }.take(2)
                    },
                    label = { Text(stringResource(R.string.payday_custom_label)) },
                    isError = isInputError,
                    supportingText = if (isInputError) {
                        { Text(stringResource(R.string.payday_custom_error)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payday_custom_input"),
                )
                if (hasCustomOverride) {
                    TextButton(
                        onClick = { onSave(null) },
                        modifier = Modifier.testTag("payday_reset_auto_btn"),
                    ) {
                        Text(stringResource(R.string.payday_reset_auto))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { parsedDay?.let(onSave) },
                enabled = parsedDay != null,
                modifier = Modifier.testTag("payday_dialog_save_btn"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
