package com.lifecalendar

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import java.text.SimpleDateFormat
import java.util.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigScreen(settingsManager: SettingsManager, onSave: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val initialName by settingsManager.goalNameFlow.collectAsState(initial = "My Goal")
    val initialStart by settingsManager.startDateFlow.collectAsState(initial = System.currentTimeMillis())
    val initialEnd by settingsManager.endDateFlow.collectAsState(initial = System.currentTimeMillis() + 86400000L * 30)
    val initialVacationStart by settingsManager.vacationStartFlow.collectAsState(initial = 0L)
    val initialVacationEnd by settingsManager.vacationEndFlow.collectAsState(initial = 0L)
    val initialIsLifeCalendar by settingsManager.isLifeCalendarFlow.collectAsState(initial = false)
    val initialUseCustomBg by settingsManager.useCustomBgFlow.collectAsState(initial = false)

    var isLifeCalendar by remember(initialIsLifeCalendar) { mutableStateOf(initialIsLifeCalendar) }
    var useCustomBg by remember(initialUseCustomBg) { mutableStateOf(initialUseCustomBg) }
    var goalName by remember(initialName) { mutableStateOf(initialName) }
    var startDate by remember(initialStart) { mutableStateOf(initialStart) }
    var endDate by remember(initialEnd) { mutableStateOf(initialEnd) }
    var vacationEnabled by remember(initialVacationStart) { mutableStateOf(initialVacationStart > 0L) }
    var vacationStart by remember(initialVacationStart) { mutableStateOf(if (initialVacationStart > 0L) initialVacationStart else System.currentTimeMillis()) }
    var vacationEnd by remember(initialVacationEnd) { mutableStateOf(if (initialVacationEnd > 0L) initialVacationEnd else System.currentTimeMillis() + 86400000L * 7) }

    val dateFormatter = remember { SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault()) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val inputStream = context.contentResolver.openInputStream(uri)
                    val outputFile = java.io.File(context.filesDir, "custom_bg.jpg")
                    val outputStream = java.io.FileOutputStream(outputFile)
                    inputStream?.copyTo(outputStream)
                    inputStream?.close()
                    outputStream.close()
                    useCustomBg = true
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        } else {
            // User cancelled picking, if it wasn't already true, revert to false to not leave a broken state
            val fileExists = java.io.File(context.filesDir, "custom_bg.jpg").exists()
            if (!fileExists) {
                useCustomBg = false
            }
        }
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        "Life Calendar",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            
            Text(
                "Configure your goal and timeline to generate your dynamic lock screen.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // Calendar Type Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Life Calendar Mode",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Switch(
                    checked = isLifeCalendar,
                    onCheckedChange = { 
                        isLifeCalendar = it
                        if (it) {
                            if (goalName == "My Goal") goalName = "My Life"
                            // If life calendar is selected, default to 80 years from birth
                            val cal = java.util.Calendar.getInstance()
                            cal.timeInMillis = startDate
                            cal.add(java.util.Calendar.YEAR, 80)
                            endDate = cal.timeInMillis
                        } else {
                            if (goalName == "My Life") goalName = "My Goal"
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }

            // Goal Name Input
            OutlinedTextField(
                value = goalName,
                onValueChange = { goalName = it },
                label = { Text(if (isLifeCalendar) "Calendar Name" else "Goal Focus") },
                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = "Edit Goal") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.outlinedTextFieldColors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)
                ),
                singleLine = true
            )

            // Date Configuration Section
            Text(
                "Timeline",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Start Date Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDatepicker(context, startDate) { 
                        startDate = it
                        if (isLifeCalendar) {
                            val cal = java.util.Calendar.getInstance()
                            cal.timeInMillis = it
                            cal.add(java.util.Calendar.YEAR, 80)
                            endDate = cal.timeInMillis
                        }
                    } },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = if (isLifeCalendar) "Birth Date" else "Start Date",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            if (isLifeCalendar) "Birth Date" else "Start Date",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Text(
                            dateFormatter.format(Date(startDate)),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // End Date Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDatepicker(context, endDate) { endDate = it } },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = if (isLifeCalendar) "Expected End Date" else "End Date",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            if (isLifeCalendar) "Expected End Date" else "Target Date",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Text(
                            dateFormatter.format(Date(endDate)),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Custom Background Image Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Custom Background",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Switch(
                    checked = useCustomBg,
                    onCheckedChange = { 
                        if (it) {
                            imagePickerLauncher.launch("image/*")
                        } else {
                            useCustomBg = false
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }

            if (useCustomBg) {
                Button(
                    onClick = { imagePickerLauncher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text("Change Background Image")
                }
            }

            // Vacation Toggle
            if (!isLifeCalendar) {
                Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Enable Vacation Period",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Switch(
                    checked = vacationEnabled,
                    onCheckedChange = { vacationEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }
            }

            if (vacationEnabled && !isLifeCalendar) {
                // Vacation Start Date Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatepicker(context, vacationStart) { vacationStart = it } },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(20.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Vacation Start Date",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                "Vacation Start",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                            Text(
                                dateFormatter.format(Date(vacationStart)),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Vacation End Date Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatepicker(context, vacationEnd) { vacationEnd = it } },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(20.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Vacation End Date",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                "Vacation End",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                            Text(
                                dateFormatter.format(Date(vacationEnd)),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Primary Action Button
            Button(
                onClick = {
                    coroutineScope.launch {
                        val vStart = if (vacationEnabled && !isLifeCalendar) vacationStart else 0L
                        val vEnd = if (vacationEnabled && !isLifeCalendar) vacationEnd else 0L
                        settingsManager.saveGoal(goalName, startDate, endDate, vStart, vEnd, isLifeCalendar, useCustomBg)
                        onSave()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(bottom = 24.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    "Set Calendar Wallpaper",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

fun showDatepicker(context: Context, initialDate: Long, onDateSelected: (Long) -> Unit) {
    val calendar = Calendar.getInstance()
    calendar.timeInMillis = initialDate
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val selCal = Calendar.getInstance()
            selCal.set(year, month, dayOfMonth, 0, 0, 0)
            selCal.set(Calendar.MILLISECOND, 0)
            onDateSelected(selCal.timeInMillis)
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    ).show()
}
