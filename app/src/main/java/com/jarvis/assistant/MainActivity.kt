package com.jarvis.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jarvis.assistant.ai.GeminiClient
import com.jarvis.assistant.ai.GeminiMessage
import com.jarvis.assistant.commands.JarvisCommandExecutor
import com.jarvis.assistant.commands.JarvisCommandParser
import com.jarvis.assistant.conversation.ConversationManager
import com.jarvis.assistant.conversation.ConversationResult
import com.jarvis.assistant.security.ApiKeyStore
import com.jarvis.assistant.voice.VoiceController
import kotlinx.coroutines.launch

private val JarvisBackground = Color(0xFF050A12)
private val JarvisSurface = Color(0xFF0B1422)
private val JarvisPrimary = Color(0xFF00C8FF)
private val JarvisText = Color(0xFFF2F8FF)
private val JarvisSecondary = Color(0xFF91A9C2)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val apiKeyStore = ApiKeyStore(applicationContext)
        val geminiClient = GeminiClient(apiKeyStore)

        setContent {
            JarvisTheme {
                JarvisApp(apiKeyStore, geminiClient)
            }
        }
    }
}

@Composable
private fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = JarvisPrimary,
            secondary = Color(0xFF00F0D0),
            background = JarvisBackground,
            surface = JarvisSurface,
            onPrimary = JarvisBackground,
            onBackground = JarvisText,
            onSurface = JarvisText
        ),
        content = content
    )
}

private data class ChatMessage(
    val text: String,
    val isUser: Boolean
)

@Composable
private fun JarvisApp(
    apiKeyStore: ApiKeyStore,
    geminiClient: GeminiClient
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    val executor = remember(context) {
        JarvisCommandExecutor(context.applicationContext)
    }

    val conversationManager = remember {
        ConversationManager(JarvisCommandParser())
    }

    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                "Ahoj! Jsem JARVIS, tvůj osobní AI asistent. " +
                    "Mohu ovládat telefon lokálně nebo využít online AI.",
                false
            )
        )
    }

    var input by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var apiKeyConfigured by remember {
        mutableStateOf(apiKeyStore.hasApiKey())
    }
    var showSettings by remember { mutableStateOf(false) }
    var apiKeyInput by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var confirmationQuestion by remember { mutableStateOf<String?>(null) }
    var voiceSubmission by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val voiceController = remember(context) {
        VoiceController(
            context = context,
            onResult = { recognizedText ->
                voiceSubmission = recognizedText
                errorMessage = null
            },
            onError = { error ->
                errorMessage = error
            },
            onListeningChanged = { listening ->
                isListening = listening
            }
        )
    }

    DisposableEffect(voiceController) {
        onDispose {
            voiceController.destroy()
        }
    }

    val microphonePermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                voiceController.startListening()
            } else {
                errorMessage = "JARVIS potřebuje povolení mikrofonu."
            }
        }

    fun addAssistantMessage(
        text: String,
        speak: Boolean = true
    ) {
        messages.add(ChatMessage(text, false))

        if (speak) {
            voiceController.speak(text)
        }
    }

    fun executeConfirmed(accepted: Boolean) {
        val result = conversationManager.confirm(accepted)
        confirmationQuestion = null

        when (result) {
            is ConversationResult.Execute -> {
                addAssistantMessage(
                    executor.execute(result.command)
                )
            }

            is ConversationResult.Cancelled -> {
                addAssistantMessage(result.message)
            }

            is ConversationResult.Ask -> {
                addAssistantMessage(result.question)
            }

            else -> Unit
        }
    }

    fun processInput(rawInput: String) {
        val prompt = rawInput.trim()

        if (prompt.isEmpty() || isLoading) return

        input = ""
        errorMessage = null

        messages.add(ChatMessage(prompt, true))

        when (val result = conversationManager.process(prompt)) {

            is ConversationResult.Execute -> {
                addAssistantMessage(
                    executor.execute(result.command)
                )
            }

            is ConversationResult.Confirm -> {
                confirmationQuestion = result.question
                addAssistantMessage(result.question)
            }

            is ConversationResult.Ask -> {
                addAssistantMessage(result.question)
            }

            is ConversationResult.Cancelled -> {
                confirmationQuestion = null
                addAssistantMessage(result.message)
            }

            is ConversationResult.Unknown -> {
                if (!apiKeyStore.hasApiKey()) {
                    addAssistantMessage(
                        "Tento dotaz vyžaduje online AI. " +
                            "Nastav Gemini API klíč v nastavení. " +
                            "Lokální ovládání telefonu funguje i bez něj."
                    )
                    return
                }

                val history = messages.dropLast(1).map {
                    GeminiMessage(
                        role = if (it.isUser) "user" else "model",
                        text = it.text
                    )
                }

                isLoading = true

                scope.launch {
                    try {
                        val response = geminiClient.generateReply(
                            prompt = prompt,
                            history = history
                        )

                        addAssistantMessage(response)

                    } catch (exception: Exception) {
                        errorMessage = exception.message
                            ?: "Nepodařilo se spojit s Gemini."

                        addAssistantMessage(
                            "Omlouvám se, online AI teď není dostupná.",
                            false
                        )
                    } finally {
                        isLoading = false
                    }
                }
            }
        }
    }

    LaunchedEffect(voiceSubmission) {
        val spokenText = voiceSubmission

        if (!spokenText.isNullOrBlank()) {
            voiceSubmission = null
            processInput(spokenText)
        }
    }

    fun startVoiceInput() {
        val permission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        )

        if (permission == PackageManager.PERMISSION_GRANTED) {
            if (isListening) {
                voiceController.stopListening()
            } else {
                voiceController.startListening()
            }
        } else {
            microphonePermissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    LaunchedEffect(messages.size, isLoading) {
        val target = messages.size - 1 + if (isLoading) 1 else 0

        if (target >= 0) {
            listState.animateScrollToItem(target)
        }
    }

    Scaffold(
        containerColor = JarvisBackground,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(JarvisSurface)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = JarvisPrimary.copy(alpha = 0.14f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.SmartToy,
                            contentDescription = null,
                            tint = JarvisPrimary,
                            modifier = Modifier.size(27.dp)
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "JARVIS",
                        color = JarvisText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .background(
                                    if (apiKeyConfigured)
                                        Color(0xFF35E69A)
                                    else Color(0xFFFFB547),
                                    CircleShape
                                )
                        )

                        Spacer(Modifier.width(6.dp))

                        Text(
                            if (apiKeyConfigured)
                                "LOCAL + ONLINE AI"
                            else
                                "LOCAL AI AKTIVNÍ",
                            color = JarvisSecondary,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }

                IconButton(onClick = {
                    apiKeyInput = ""
                    showSettings = true
                }) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Nastavení",
                        tint = JarvisSecondary
                    )
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(JarvisSurface)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                errorMessage?.let {
                    Text(
                        it,
                        color = Color(0xFFFF7B86),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(
                            horizontal = 8.dp,
                            vertical = 5.dp
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text("Napiš zprávu JARVISu…")
                        },
                        shape = RoundedCornerShape(26.dp),
                        maxLines = 4,
                        enabled = !isLoading,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                processInput(input)
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JarvisPrimary,
                            unfocusedBorderColor = Color(0xFF20364D),
                            focusedTextColor = JarvisText,
                            unfocusedTextColor = JarvisText,
                            cursorColor = JarvisPrimary
                        )
                    )

                    Spacer(Modifier.width(5.dp))

                    FilledIconButton(
                        onClick = { startVoiceInput() },
                        modifier = Modifier.size(46.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isListening)
                                Color(0xFFFF5364)
                            else
                                Color(0xFF12243A),
                            contentColor = if (isListening)
                                Color.White
                            else
                                JarvisPrimary
                        )
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = "Mikrofon"
                        )
                    }

                    Spacer(Modifier.width(5.dp))

                    FilledIconButton(
                        onClick = {
                            processInput(input)
                        },
                        enabled = input.isNotBlank() && !isLoading,
                        modifier = Modifier.size(46.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = JarvisPrimary,
                            contentColor = JarvisBackground,
                            disabledContainerColor = Color(0xFF20364D),
                            disabledContentColor = JarvisSecondary
                        )
                    ) {
                        Icon(
                            Icons.Default.ArrowUpward,
                            contentDescription = "Odeslat"
                        )
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                horizontal = 14.dp,
                vertical = 18.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(messages) { message ->
                MessageBubble(message)
            }

            if (isLoading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            color = JarvisPrimary,
                            strokeWidth = 2.dp
                        )

                        Spacer(Modifier.width(10.dp))

                        Text(
                            "JARVIS přemýšlí…",
                            color = JarvisSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = {
                showSettings = false
            },
            containerColor = JarvisSurface,
            title = {
                Text(
                    "Gemini API",
                    color = JarvisText,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Vlož svůj Gemini API klíč. JARVIS ho uloží zašifrovaně pomocí Android Keystore.",
                        color = JarvisSecondary,
                        fontSize = 13.sp
                    )

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text("Gemini API klíč")
                        },
                        placeholder = {
                            Text("AIza…")
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = JarvisPrimary,
                            unfocusedBorderColor = Color(0xFF20364D),
                            focusedTextColor = JarvisText,
                            unfocusedTextColor = JarvisText
                        )
                    )

                    if (apiKeyConfigured) {
                        Text(
                            "API klíč je již uložen. Zadáním nového ho nahradíš.",
                            color = Color(0xFF35E69A),
                            fontSize = 12.sp
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        try {
                            apiKeyStore.saveApiKey(apiKeyInput)
                            apiKeyConfigured = true
                            apiKeyInput = ""
                            errorMessage = null
                            showSettings = false
                        } catch (exception: Exception) {
                            errorMessage = exception.message
                                ?: "API klíč se nepodařilo uložit."
                        }
                    },
                    enabled = apiKeyInput.isNotBlank()
                ) {
                    Text(
                        "ULOŽIT",
                        color = JarvisPrimary
                    )
                }
            },
            dismissButton = {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (apiKeyConfigured) {
                        TextButton(
                            onClick = {
                                apiKeyStore.clearApiKey()
                                apiKeyConfigured = false
                                apiKeyInput = ""
                                showSettings = false
                            }
                        ) {
                            Text(
                                "ODSTRANIT KLÍČ",
                                color = Color(0xFFFF7B86)
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            showSettings = false
                        }
                    ) {
                        Text(
                            "ZAVŘÍT",
                            color = JarvisSecondary
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser)
            Arrangement.End
        else
            Arrangement.Start
    ) {
        Surface(
            color = if (message.isUser)
                Color(0xFF12334A)
            else
                JarvisSurface,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            modifier = Modifier.widthIn(max = 330.dp)
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = 15.dp,
                    vertical = 12.dp
                )
            ) {
                Text(
                    if (message.isUser) "TY" else "JARVIS",
                    color = JarvisPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    message.text,
                    color = JarvisText,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}
