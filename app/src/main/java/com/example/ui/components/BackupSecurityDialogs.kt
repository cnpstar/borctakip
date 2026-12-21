package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.BackupPayload
import com.example.security.EncryptedBackupManager
import com.example.security.PasswordStrength
import com.example.ui.theme.LocalVadeColors

@Composable
fun EncryptedExportPasswordDialog(
    onDismiss: () -> Unit,
    onConfirmPassword: (CharArray) -> Unit,
) {
    val vade = LocalVadeColors.current
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val strength = remember(password) { EncryptedBackupManager.evaluatePasswordStrength(password) }
    val strengthColor = when (strength) {
        PasswordStrength.TOO_SHORT -> MaterialTheme.colorScheme.error
        PasswordStrength.WEAK -> vade.overdue
        PasswordStrength.FAIR -> vade.dueSoon
        PasswordStrength.STRONG, PasswordStrength.VERY_STRONG -> vade.paid
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.EnhancedEncryption,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("Şifreli Yedek Parolası (.vpbackup)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Yedeğiniz AES-256-GCM + PBKDF2 ile cihazınızda şifrelenir. Parolayı unutursanız yedeği geri yükleyemezsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        error = null
                    },
                    label = { Text("Yedek Parolası (en az 8 karakter)") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Parolayı gizle" else "Parolayı göster",
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encrypted_export_password_input"),
                )

                if (password.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Parola Gücü",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = strength.labelTr,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = strengthColor,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { strength.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = strengthColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round,
                        )
                    }
                }

                OutlinedTextField(
                    value = confirm,
                    onValueChange = {
                        confirm = it
                        error = null
                    },
                    label = { Text("Parolayı Tekrar Girin") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encrypted_export_confirm_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        password.length < EncryptedBackupManager.MIN_PASSWORD_LENGTH ->
                            error = "Parola en az ${EncryptedBackupManager.MIN_PASSWORD_LENGTH} karakter olmalıdır."
                        password != confirm ->
                            error = "Girilen parolalar eşleşmiyor."
                        else -> {
                            val chars = password.toCharArray()
                            password = ""
                            confirm = ""
                            onConfirmPassword(chars)
                        }
                    }
                },
                modifier = Modifier.testTag("encrypted_export_confirm_btn"),
            ) {
                Text("Şifrele ve Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        },
    )
}

@Composable
fun EncryptedImportPasswordDialog(
    isDecrypting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSubmitPassword: (CharArray) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isDecrypting) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Filled.LockOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("Şifreli Yedeği Aç") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Bu dosya AES-256-GCM ile şifrelenmiş bir VadePlan yedeğidir. Çözmek için yedek parolanızı girin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    enabled = !isDecrypting,
                    label = { Text("Yedek Parolası") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    isError = !errorMessage.isNullOrBlank(),
                    supportingText = errorMessage?.let { msg -> { Text(msg) } },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showPassword) "Gizle" else "Göster",
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encrypted_import_password_input"),
                )
                if (isDecrypting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Şifre çözülüyor ve bütünlük doğrulanıyor...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chars = password.toCharArray()
                    password = ""
                    onSubmitPassword(chars)
                },
                enabled = !isDecrypting && password.isNotEmpty(),
                modifier = Modifier.testTag("encrypted_import_submit_btn"),
            ) {
                Text("Çöz ve İncele")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDecrypting,
            ) {
                Text("İptal")
            }
        },
    )
}

@Composable
fun BackupRestoreConfirmDialog(
    payload: BackupPayload,
    isEncryptedSource: Boolean,
    onDismiss: () -> Unit,
    onConfirmRestore: (applyPersonalization: Boolean) -> Unit,
) {
    var applyPersonalization by remember(payload) {
        mutableStateOf(payload.personalization != null)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Restore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text("Yedeği Geri Yükle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val totalInstallmentCount = remember(payload) {
                    payload.debts.sumOf { it.second.size }
                }
                Text(
                    text = if (isEncryptedSource) {
                        "Şifreli yedek başarıyla doğrulandı (Şema v${payload.schemaVersion}). Geri yükleme mevcut kayıtların üzerine yazacaktır:"
                    } else {
                        "JSON yedeği doğrulandı (Şema v${payload.schemaVersion}). Geri yükleme mevcut kayıtların üzerine yazacaktır:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "• ${payload.debts.size} borç planı ($totalInstallmentCount taksit)",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = "• ${payload.incomes.size} gelir · ${payload.savingsAssets.size} varlık · ${payload.goals.size} hedef",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = "• ${payload.personalLedger.size} kişi kaydı · ${payload.annualExpenses.size} yıllık gider",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                if (payload.personalization != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp),
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = applyPersonalization,
                                onCheckedChange = { applyPersonalization = it },
                                modifier = Modifier.testTag("restore_apply_personalization_checkbox"),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Kişiselleştirme ayarlarını da uygula",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Tema, renk paleti, Ana Ekran sırası, etiketler ve bildirim tercihleri uygulanır. API anahtarı ve kilit ayarları güvenlik için yedeğe alınmaz.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRestore(applyPersonalization) },
                modifier = Modifier.testTag("confirm_backup_restore_btn"),
            ) {
                Text("Geri Yükle (${payload.totalFinancialRecords})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        },
    )
}

@Composable
fun PanicWipeConfirmDialog(
    onDismiss: () -> Unit,
    onConfirmWipe: () -> Unit,
) {
    var step by remember { mutableIntStateOf(1) }
    var confirmText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (step == 1) Icons.Filled.WarningAmber else Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
        title = {
            Text(
                text = if (step == 1) "Acil Durum Sıfırlama (Panik Silme)" else "Son Onay — Kalıcı Silme",
                color = MaterialTheme.colorScheme.error,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step == 1) {
                    Text(
                        text = "Bu işlem geri alınamaz! Cihazdaki TÜM finansal verileriniz, borçlarınız, gelirleriniz, varlıklarınız, AI analiz geçmişiniz, Gemini API anahtarınız, Keystore şifreleme anahtarlarınız, tercihleriniz ve önbellek dosyaları kalıcı olarak silinecektir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Devam etmeden önce şifreli bir .vpbackup yedeği almanız önerilir.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(
                        text = "Onaylamak için aşağıya SİL yazın. Sonrasında biyometrik / cihaz kilidi doğrulaması istenecektir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = confirmText,
                        onValueChange = { confirmText = it },
                        label = { Text("Onay kelimesi: SİL") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("panic_wipe_confirm_input"),
                    )
                }
            }
        },
        confirmButton = {
            if (step == 1) {
                Button(
                    onClick = { step = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("panic_wipe_step1_btn"),
                ) {
                    Text("Devam Et")
                }
            } else {
                val matched = confirmText.trim().equals("SİL", ignoreCase = true) ||
                    confirmText.trim().equals("SIL", ignoreCase = true)
                Button(
                    onClick = onConfirmWipe,
                    enabled = matched,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("panic_wipe_final_btn"),
                ) {
                    Text("Tüm Verileri Kalıcı Sil")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        },
    )
}
