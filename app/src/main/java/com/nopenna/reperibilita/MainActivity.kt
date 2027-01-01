package com.nopenna.reperibilita

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.nopenna.reperibilita.data.CallRecord
import com.nopenna.reperibilita.data.CallRecordDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*

enum class VoiceField {
    NAME, PHONE, LOCATION, PROBLEM
}

class MainActivity : ComponentActivity() {

    private lateinit var database: CallRecordDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        database = CallRecordDatabase.getDatabase(this)

        val startRegistrationOnOpen = intent.getBooleanExtra("EXTRA_START_REGISTRATION", false)

        setContent {
            AppTheme {
                MainScreen(
                    database = database,
                    startRegistrationOnOpen = startRegistrationOnOpen,
                    onOverlayPermissionCheck = { checkOverlayPermission() }
                )
            }
        }

        // Richiediamo i permessi di sistema standard
        requestStandardPermissions()
    }

    private fun requestStandardPermissions() {
        val permissionsToRequest = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.READ_PHONE_STATE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }


        if (permissionsToRequest.isNotEmpty()) {
            requestPermissions(permissionsToRequest.toTypedArray(), 101)
        }
    }

    private fun checkOverlayPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else {
            true
        }
    }
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF1E88E5),      // Blu tecnologico
            secondary = Color(0xFFE53935),    // Rosso bolla
            background = Color(0xFF121212),   // Grigio scuro premium
            surface = Color(0xFF1E1E1E),      // Superfici card
            onPrimary = Color.white,
            onBackground = Color.white,
            onSurface = Color.white
        ),
        content = content
    )
}

private val Color.Companion.white get() = Color(0xFFFFFFFF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    database: CallRecordDatabase,
    startRegistrationOnOpen: Boolean,
    onOverlayPermissionCheck: () -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val records by database.callRecordDao().getAllRecords().collectAsState(initial = emptyList())

    // Stato impostazioni email
    val sharedPrefs = remember { context.getSharedPreferences("nopenna_prefs", Context.MODE_PRIVATE) }
    var officeEmail by remember { mutableStateOf(sharedPrefs.getString("office_email", "") ?: "") }

    // Dialogs visibility
    var showAddDialog by remember { mutableStateOf(startRegistrationOnOpen) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<CallRecord?>(null) }
    
    // Controllo permessi overlay sullo schermo
    var hasOverlayPermission by remember { mutableStateOf(onOverlayPermissionCheck()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Registro Reperibilità", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Impostazioni Email")
                    }
                    IconButton(onClick = { exportToCsv(records, officeEmail, context) }) {
                        Icon(Icons.Default.Share, contentDescription = "Esporta CSV ed Invia")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nuova Chiamata")
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp)
        ) {
            // Se manca il permesso di sovrapposizione schermo, mostriamo un avviso chiaro
            if (!hasOverlayPermission) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bolla Chiamate Disattivata", fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Abilita la sovrapposizione per mostrare la bolla automatica durante le chiamate.", fontSize = 12.sp, color = Color.LightGray)
                        }
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    context.startActivity(intent)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Text("ATTIVA", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Lista delle chiamate registrate
            if (records.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.PhoneCallback,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Nessuna chiamata registrata oggi.",
                            color = Color.LightGray,
                            fontSize = 16.sp
                        )
                        Text(
                            "La bolla flottante apparirà durante la telefonata.",
                            color = Color.Gray,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(records) { record ->
                        CallRecordCard(
                            record = record,
                            onEditClick = { editingRecord = record },
                            onDeleteClick = {
                                scope.launch {
                                    database.callRecordDao().deleteRecord(record)
                                    Toast.makeText(context, "Chiamata eliminata", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // Effettuiamo un check periodico del permesso overlay quando rientra in primo piano
    DisposableEffect(Unit) {
        hasOverlayPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }
        onDispose {}
    }

    // Dialog di aggiunta record
    if (showAddDialog) {
        CallFormDialog(
            title = "Nuova Chiamata",
            onDismiss = { 
                showAddDialog = false 
                if (startRegistrationOnOpen) {
                    (context as? Activity)?.finish()
                }
            },
            onSave = { record ->
                scope.launch {
                    database.callRecordDao().insertRecord(record)
                    showAddDialog = false
                    Toast.makeText(context, "Chiamata salvata", Toast.LENGTH_SHORT).show()
                    if (startRegistrationOnOpen) {
                        (context as? Activity)?.finish()
                    }
                }
            }
        )
    }

    // Dialog di modifica record
    editingRecord?.let { record ->
        CallFormDialog(
            title = "Modifica Chiamata",
            initialRecord = record,
            onDismiss = { editingRecord = null },
            onSave = { updatedRecord ->
                scope.launch {
                    database.callRecordDao().updateRecord(updatedRecord)
                    editingRecord = null
                    Toast.makeText(context, "Chiamata aggiornata", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    // Dialog impostazioni email
    if (showSettingsDialog) {
        SettingsDialog(
            currentEmail = officeEmail,
            onDismiss = { showSettingsDialog = false },
            onSave = { newEmail ->
                officeEmail = newEmail
                sharedPrefs.edit().putString("office_email", newEmail).apply()
                showSettingsDialog = false
                Toast.makeText(context, "Email salvata", Toast.LENGTH_SHORT).show()
            },
            onClearAllData = {
                scope.launch {
                    database.callRecordDao().deleteAllRecords()
                    showSettingsDialog = false
                    Toast.makeText(context, "Cronologia chiamate cancellata (Reset)", Toast.LENGTH_LONG).show()
                }
            }
        )
    }
}

@Composable
fun CallRecordCard(
    record: CallRecord,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = record.formattedDateTime,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp
                )
                Row {
                    IconButton(onClick = onEditClick, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Modifica", tint = Color.LightGray)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Elimina", tint = MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Nome e Telefono
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Person, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = record.userName.ifBlank { "Nessun nome" }, fontWeight = FontWeight.SemiBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Default.Phone, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = record.userPhone.ifBlank { "Nessun telefono" })
            }

            // Luogo
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = record.location.ifBlank { "Nessun luogo" }, color = Color.LightGray)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = Color.DarkGray, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(8.dp))

            // Problema
            Text("Problema:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.Gray)
            Text(
                text = record.problem.ifBlank { "Nessun problema descritto" },
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminare la chiamata?") },
            text = { Text("Questa operazione rimuoverà definitivamente la chiamata dal registro.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteClick()
                    showDeleteConfirm = false
                }) {
                    Text("ELIMINA", color = MaterialTheme.colorScheme.secondary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("ANNULLA", color = Color.LightGray)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallFormDialog(
    title: String,
    initialRecord: CallRecord? = null,
    onDismiss: () -> Unit,
    onSave: (CallRecord) -> Unit
) {
    val context = LocalContext.current

    // Campi stato
    var userName by remember { mutableStateOf(initialRecord?.userName ?: "") }
    var userPhone by remember { mutableStateOf(initialRecord?.userPhone ?: "") }
    var location by remember { mutableStateOf(initialRecord?.location ?: "") }
    var problem by remember { mutableStateOf(initialRecord?.problem ?: "") }

    var activeVoiceField by remember { mutableStateOf<VoiceField?>(null) }

    // Launcher per il riconoscimento vocale nativo di Google
    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val data = result.data
                val spokenResults = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val spokenText = spokenResults?.firstOrNull() ?: ""
                
                when (activeVoiceField) {
                    VoiceField.NAME -> userName = spokenText
                    VoiceField.PHONE -> {
                        // Puliamo il numero da spazi per comodità
                        userPhone = spokenText.replace(" ", "")
                    }
                    VoiceField.LOCATION -> location = spokenText
                    VoiceField.PROBLEM -> problem = spokenText
                    else -> {}
                }
            }
            activeVoiceField = null
        }
    )

    fun startSpeechRecognizer(field: VoiceField, prompt: String) {
        activeVoiceField = field
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.ITALIAN.toString())
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
        }
        try {
            speechRecognizerLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Dettatura non supportata su questo telefono", Toast.LENGTH_SHORT).show()
            activeVoiceField = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("ANNULLA", color = Color.LightGray, fontSize = 14.sp)
                    }
                    Button(
                        onClick = {
                            val finalTimestamp = initialRecord?.timestamp ?: System.currentTimeMillis()
                            val finalDateTime = initialRecord?.formattedDateTime ?: SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
                            val record = CallRecord(
                                id = initialRecord?.id ?: 0,
                                timestamp = finalTimestamp,
                                formattedDateTime = finalDateTime,
                                userName = userName,
                                userPhone = userPhone,
                                location = location,
                                problem = problem
                            )
                            onSave(record)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("SALVA", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Info data auto
                Text(
                    text = "Data/Ora automatica: " + (initialRecord?.formattedDateTime ?: SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())),
                    fontSize = 12.sp,
                    color = Color.LightGray
                )

                // Campo Nome
                OutlinedTextField(
                    value = userName,
                    onValueChange = { userName = it },
                    label = { Text("Nome e cognome utente") },
                    trailingIcon = {
                        IconButton(onClick = { startSpeechRecognizer(VoiceField.NAME, "Mi dici il tuo nome e cognome?") }) {
                            Icon(Icons.Default.Mic, contentDescription = "Dettatura vocale")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Campo Telefono con tastiera numerica telefonica
                OutlinedTextField(
                    value = userPhone,
                    onValueChange = { userPhone = it },
                    label = { Text("Telefono utente (Tastiera Numerica)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    trailingIcon = {
                        IconButton(onClick = { startSpeechRecognizer(VoiceField.PHONE, "Qual è il tuo numero di telefono?") }) {
                            Icon(Icons.Default.Mic, contentDescription = "Dettatura vocale")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Campo Luogo
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Luogo (es. pronto soccorso rivoli)") },
                    trailingIcon = {
                        IconButton(onClick = { startSpeechRecognizer(VoiceField.LOCATION, "Luogo da dove chiami?") }) {
                            Icon(Icons.Default.Mic, contentDescription = "Dettatura vocale")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Campo Problema
                OutlinedTextField(
                    value = problem,
                    onValueChange = { problem = it },
                    label = { Text("Descrizione problema") },
                    trailingIcon = {
                        IconButton(onClick = { startSpeechRecognizer(VoiceField.PROBLEM, "Descrivi il problema riscontrato") }) {
                            Icon(Icons.Default.Mic, contentDescription = "Dettatura vocale")
                        }
                    },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {},
        dismissButton = {}
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(
    currentEmail: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onClearAllData: () -> Unit
) {
    var email by remember { mutableStateOf(currentEmail) }
    var showConfirmReset by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Impostazioni", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Inserisci l'indirizzo email dell'ufficio a cui inviare il file CSV a fine giornata:", fontSize = 14.sp)
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email ufficio") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                
                Divider(color = Color.DarkGray, thickness = 0.5.dp)
                
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Svuota Registro", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                    Text("Elimina definitivamente tutte le chiamate memorizzate (es. per il cambio turno mensile).", fontSize = 12.sp, color = Color.LightGray)
                    Button(
                        onClick = { showConfirmReset = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("CANCELLA TUTTI I DATI (RESET)", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(email) }) {
                Text("SALVA", fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("ANNULLA", color = Color.LightGray)
            }
        }
    )

    if (showConfirmReset) {
        AlertDialog(
            onDismissRequest = { showConfirmReset = false },
            title = { Text("Confermi il Reset Totale?") },
            text = { Text("Questa operazione eliminerà permanentemente tutte le chiamate dal registro. L'email configurata rimarrà salvata.") },
            confirmButton = {
                TextButton(onClick = {
                    onClearAllData()
                    showConfirmReset = false
                }) {
                    Text("CONFERMA RESET", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmReset = false }) {
                    Text("ANNULLA", color = Color.LightGray)
                }
            }
        )
    }
}

// Logica per esportare in CSV e inviare come allegato
fun exportToCsv(records: List<CallRecord>, officeEmail: String, context: Context) {
    if (records.isEmpty()) {
        Toast.makeText(context, "Il registro è vuoto!", Toast.LENGTH_SHORT).show()
        return
    }

    val dateStr = SimpleDateFormat("dd_MM_yyyy", Locale.getDefault()).format(Date())
    val fileName = "Reperibilita_$dateStr.csv"
    val file = File(context.cacheDir, fileName)

    try {
        val writer = FileWriter(file)
        // Usiamo punto e virgola ';' per renderlo leggibile in Excel in Italiano
        writer.append("Data e Ora;Nome Utente;Telefono Utente;Luogo;Problema\n")
        
        for (record in records) {
            val sanitizedName = record.userName.replace(";", ",")
            val sanitizedPhone = record.userPhone.replace(";", ",")
            val sanitizedLocation = record.location.replace(";", ",")
            val sanitizedProblem = record.problem.replace(";", ",").replace("\n", " ")
            writer.append("${record.formattedDateTime};$sanitizedName;$sanitizedPhone;$sanitizedLocation;$sanitizedProblem\n")
        }
        writer.flush()
        writer.close()

        val fileUri: Uri = FileProvider.getUriForFile(
            context,
            "com.nopenna.reperibilita.fileprovider",
            file
        )

        val emailIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/comma-separated-values"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(officeEmail))
            putExtra(Intent.EXTRA_SUBJECT, "Registro Reperibilità - $dateStr")
            putExtra(Intent.EXTRA_TEXT, "Ciao,\n\nIn allegato trovi il registro delle chiamate di reperibilità di oggi ($dateStr).\n\nSaluti")
            putExtra(Intent.EXTRA_STREAM, fileUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(emailIntent, "Invia Email..."))
    } catch (e: Exception) {
        Toast.makeText(context, "Errore nella generazione del CSV: ${e.message}", Toast.LENGTH_LONG).show()
    }
}
