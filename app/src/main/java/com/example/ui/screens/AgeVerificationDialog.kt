package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AgeVerificationUtils
import com.example.model.ContentMode
import com.example.model.UserProfile
import com.example.ui.components.AppIcons
import com.example.ui.theme.CosmicCyan
import com.example.ui.theme.DeepIndigoContainer
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.ErrorContainerDark
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.EtherealViolet
import com.example.ui.theme.GeminiBlue
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.OnSurfaceSecondary
import com.example.ui.theme.SubtleBorder
import java.util.Calendar
import java.util.TimeZone

private val MONTHS_ID = listOf(
    "Januari", "Februari", "Maret", "April", "Mei", "Juni",
    "Juli", "Agustus", "September", "Oktober", "November", "Desember"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgeVerificationDialog(
    existingProfile: UserProfile?,
    initialRequestedMode: ContentMode,
    onDismiss: () -> Unit,
    onSave: (birthYear: Int, birthMonth: Int, birthDay: Int, mode: ContentMode) -> Unit
) {
    val hasExisting = existingProfile?.hasBirthDate == true
    var dayText by remember(existingProfile) {
        mutableStateOf(if (hasExisting) existingProfile.birthDay.toString() else "1")
    }
    var selectedMonth by remember(existingProfile) {
        mutableIntStateOf(if (hasExisting) existingProfile.birthMonth.toInt() else 1)
    }
    var yearText by remember(existingProfile) {
        mutableStateOf(if (hasExisting) existingProfile.birthYear.toString() else "")
    }
    var selectedMode by remember(existingProfile, initialRequestedMode) {
        mutableStateOf(
            if (hasExisting) {
                if (initialRequestedMode == ContentMode.NSFW && existingProfile.isVerifiedAdult) {
                    ContentMode.NSFW
                } else {
                    existingProfile.resolvedContentMode
                }
            } else {
                initialRequestedMode
            }
        )
    }
    var monthDropdownExpanded by remember { mutableStateOf(false) }
    var showCalendarPicker by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val parsedDay = dayText.toIntOrNull()
    val parsedYear = yearText.toIntOrNull()
    val isDateValid = parsedDay != null && parsedYear != null &&
        AgeVerificationUtils.isValidBirthDate(parsedYear, selectedMonth, parsedDay)
    val computedAge = if (isDateValid) {
        AgeVerificationUtils.calculateAgeYears(parsedYear, selectedMonth, parsedDay)
    } else {
        null
    }
    val isAdult = (computedAge ?: 0) >= 18

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MidnightSurface,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.VerifiedUser,
                        contentDescription = null,
                        tint = CosmicCyan,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Verifikasi Umur & Mode Konten",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Masukkan tanggal lahir Anda. Usia 18+ dapat mengaktifkan Mode NSFW (18+), sedangkan di bawah 18 tahun otomatis menggunakan Mode Non-NSFW.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnSurfaceSecondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tanggal Lahir",
                            style = MaterialTheme.typography.labelLarge,
                            color = GeminiBlue
                        )
                        OutlinedButton(
                            onClick = { showCalendarPicker = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, GeminiBlue.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("open_calendar_picker_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DateRange,
                                contentDescription = null,
                                tint = GeminiBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pilih Kalender",
                                style = MaterialTheme.typography.labelMedium,
                                color = GeminiBlue
                            )
                        }
                    }

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GeminiBlue,
                        unfocusedBorderColor = SubtleBorder,
                        focusedLabelColor = GeminiBlue,
                        unfocusedLabelColor = OnSurfaceSecondary,
                        cursorColor = GeminiBlue
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = dayText,
                            onValueChange = { input ->
                                if (input.length <= 2 && input.all { it.isDigit() }) {
                                    dayText = input
                                    formError = null
                                }
                            },
                            label = { Text("Tgl") },
                            placeholder = { Text("15") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(0.9f)
                                .testTag("dob_day_input")
                        )

                        Box(modifier = Modifier.weight(1.6f)) {
                            OutlinedTextField(
                                value = MONTHS_ID[selectedMonth - 1],
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Bulan") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dob_month_input")
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { monthDropdownExpanded = true }
                            )
                            DropdownMenu(
                                expanded = monthDropdownExpanded,
                                onDismissRequest = { monthDropdownExpanded = false }
                            ) {
                                MONTHS_ID.forEachIndexed { idx, monthName ->
                                    DropdownMenuItem(
                                        text = { Text(monthName) },
                                        onClick = {
                                            selectedMonth = idx + 1
                                            monthDropdownExpanded = false
                                            formError = null
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = yearText,
                            onValueChange = { input ->
                                if (input.length <= 4 && input.all { it.isDigit() }) {
                                    yearText = input
                                    formError = null
                                }
                            },
                            label = { Text("Tahun") },
                            placeholder = { Text("2000") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("dob_year_input")
                        )
                    }

                    // Live Age Verification Status Banner
                    if (computedAge != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isAdult) {
                                CosmicCyan.copy(alpha = 0.12f)
                            } else {
                                ErrorContainerDark
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isAdult) CosmicCyan.copy(alpha = 0.45f) else ErrorRed.copy(alpha = 0.45f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isAdult) AppIcons.VerifiedUser else Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (isAdult) CosmicCyan else ErrorRed,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (isAdult) {
                                        "Usia terhitung: $computedAge tahun (Terverifikasi 18+)"
                                    } else {
                                        "Usia terhitung: $computedAge tahun (<18) — Mode NSFW dikunci"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isAdult) CosmicCyan else ErrorRed
                                )
                            }
                        }
                    } else if (yearText.length == 4) {
                        Text(
                            text = "Tanggal lahir tidak valid atau berada di masa depan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorRed
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Pilih Mode Roleplay",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Mode NON-NSFW card
                    val nonSelected = !isAdult || selectedMode == ContentMode.NON_NSFW
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedMode = ContentMode.NON_NSFW }
                            .testTag("mode_non_nsfw_option"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (nonSelected) DeepIndigoContainer else ElevatedSurface,
                        border = BorderStroke(
                            1.5.dp,
                            if (nonSelected) GeminiBlue else SubtleBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AppIcons.Shield,
                                contentDescription = null,
                                tint = GeminiBlue,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mode Non-NSFW (Semua Umur)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (nonSelected) GeminiBlue else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Filter aman untuk <18 tahun maupun umum. Cerita bebas konten eksplisit.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnSurfaceSecondary
                                )
                            }
                        }
                    }

                    // Mode NSFW 18+ card
                    val nsfwSelected = isAdult && selectedMode == ContentMode.NSFW
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = isAdult) {
                                selectedMode = ContentMode.NSFW
                            }
                            .testTag("mode_nsfw_option"),
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            nsfwSelected -> EtherealViolet.copy(alpha = 0.2f)
                            isAdult -> ElevatedSurface
                            else -> ElevatedSurface.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            1.5.dp,
                            when {
                                nsfwSelected -> EtherealViolet
                                isAdult -> SubtleBorder
                                else -> SubtleBorder.copy(alpha = 0.4f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isAdult) AppIcons.VerifiedUser else Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = if (isAdult) EtherealViolet else OnSurfaceSecondary.copy(alpha = 0.5f),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mode NSFW / Dewasa (18+)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isAdult) {
                                        if (nsfwSelected) EtherealViolet else MaterialTheme.colorScheme.onSurface
                                    } else {
                                        OnSurfaceSecondary.copy(alpha = 0.55f)
                                    }
                                )
                                Text(
                                    text = if (isAdult) {
                                        "Fiksi dewasa yang intens, gelap, dan dramatis (khusus 18+ terverifikasi)."
                                    } else {
                                        "Terkunci — isi tanggal lahir berusia minimal 18 tahun untuk membuka mode ini."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnSurfaceSecondary.copy(alpha = if (isAdult) 1f else 0.6f)
                                )
                            }
                        }
                    }

                    if (formError != null) {
                        Text(
                            text = formError ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorRed
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("age_gate_cancel_button")
                    ) {
                        Text("Batal", color = OnSurfaceSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val d = dayText.toIntOrNull()
                            val y = yearText.toIntOrNull()
                            if (d == null || y == null || !AgeVerificationUtils.isValidBirthDate(y, selectedMonth, d)) {
                                formError = "Masukkan tanggal lahir yang valid terlebih dahulu."
                            } else {
                                val effectiveMode = if (AgeVerificationUtils.isAdult(y, selectedMonth, d)) {
                                    selectedMode
                                } else {
                                    ContentMode.NON_NSFW
                                }
                                onSave(y, selectedMonth, d, effectiveMode)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAdult && selectedMode == ContentMode.NSFW) EtherealViolet else GeminiBlue,
                            contentColor = Color(0xFF06162E)
                        ),
                        modifier = Modifier.testTag("age_gate_save_button")
                    ) {
                        Text(
                            text = "Verifikasi & Simpan",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showCalendarPicker) {
        val currentMillis = System.currentTimeMillis()
        val initialMillis = if (isDateValid) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(parsedYear, selectedMonth - 1, parsedDay, 12, 0, 0)
            }.timeInMillis
        } else {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                set(2000, Calendar.JANUARY, 1, 12, 0, 0)
            }.timeInMillis
        }

        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= currentMillis
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { showCalendarPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            yearText = cal.get(Calendar.YEAR).toString()
                            selectedMonth = cal.get(Calendar.MONTH) + 1
                            dayText = cal.get(Calendar.DAY_OF_MONTH).toString()
                            formError = null
                        }
                        showCalendarPicker = false
                    }
                ) {
                    Text("Pilih", color = GeminiBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCalendarPicker = false }) {
                    Text("Batal", color = OnSurfaceSecondary)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
