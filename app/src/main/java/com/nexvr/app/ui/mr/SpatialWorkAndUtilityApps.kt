package com.nexvr.app.ui.mr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvr.app.data.model.NexVrSettings
import com.nexvr.app.mr.spatial.SpatialWebSession
import com.nexvr.app.mr.spatial.SpatialWebViewport
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexWarning
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SpatialNotesApp(
    noteText: String,
    onNoteChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("NEXVR Notes", style = MaterialTheme.typography.titleMedium, color = NexCyan)
            OutlinedButton(
                onClick = { onNoteChange("") },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(26.dp)
            ) {
                Text("Clear", fontSize = 10.sp, color = NexTextSecondary)
            }
        }
        Surface(
            color = NexSurface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexBorder),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            BasicTextField(
                value = noteText,
                onValueChange = onNoteChange,
                textStyle = TextStyle(color = NexTextPrimary, fontSize = 13.sp, lineHeight = 18.sp),
                cursorBrush = SolidColor(NexCyan),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            )
        }
    }
}

@Composable
fun SpatialCalculatorApp() {
    var display by remember { mutableStateOf("0") }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var storedValue by remember { mutableStateOf<Double?>(null) }
    var resetOnNextDigit by remember { mutableStateOf(false) }

    fun evaluate(op: String, a: Double, b: Double): Double = when (op) {
        "+" -> a + b
        "-" -> a - b
        "×" -> a * b
        "÷" -> if (b == 0.0) Double.NaN else a / b
        else -> b
    }

    fun formatNum(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "Error"
        return if (v % 1.0 == 0.0 && kotlin.math.abs(v) < 1e12) {
            v.toLong().toString()
        } else {
            String.format(Locale.US, "%.6f", v).trimEnd('0').trimEnd('.')
        }
    }

    fun onKey(key: String) {
        when (key) {
            "C" -> {
                display = "0"; pendingOp = null; storedValue = null; resetOnNextDigit = false
            }
            "±" -> {
                val cur = display.toDoubleOrNull() ?: return
                display = formatNum(-cur)
            }
            "%" -> {
                val cur = display.toDoubleOrNull() ?: return
                display = formatNum(cur / 100.0)
            }
            "+", "-", "×", "÷" -> {
                val cur = display.toDoubleOrNull() ?: 0.0
                if (pendingOp != null && storedValue != null && !resetOnNextDigit) {
                    val res = evaluate(pendingOp!!, storedValue!!, cur)
                    storedValue = res
                    display = formatNum(res)
                } else {
                    storedValue = cur
                }
                pendingOp = key
                resetOnNextDigit = true
            }
            "=" -> {
                val cur = display.toDoubleOrNull() ?: 0.0
                if (pendingOp != null && storedValue != null) {
                    val res = evaluate(pendingOp!!, storedValue!!, cur)
                    display = formatNum(res)
                    storedValue = null
                    pendingOp = null
                    resetOnNextDigit = true
                }
            }
            "." -> {
                if (resetOnNextDigit) {
                    display = "0."
                    resetOnNextDigit = false
                } else if (!display.contains(".")) {
                    display += "."
                }
            }
            else -> {
                display = if (display == "0" || resetOnNextDigit || display == "Error") {
                    resetOnNextDigit = false
                    key
                } else {
                    display + key
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = NexBlack,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = pendingOp?.let { "${storedValue?.let(::formatNum).orEmpty()} $it" } ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = NexCyan
                )
                Text(
                    text = display,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = NexTextPrimary,
                    maxLines = 1
                )
            }
        }

        val rows = listOf(
            listOf("C", "±", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "=")
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { key ->
                    val isOp = key in setOf("÷", "×", "-", "+", "=")
                    val isUtil = key in setOf("C", "±", "%")
                    val weight = if (key == "0") 2f else 1f
                    Surface(
                        color = when {
                            key == "=" -> NexCyan
                            isOp -> NexPurple.copy(alpha = 0.35f)
                            isUtil -> NexSurfaceElevated
                            else -> NexSurface
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isOp) NexPurple else NexBorder),
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onKey(key) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (key == "=") NexBlack else NexTextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpatialScriptApp(
    scriptText: String,
    onScriptChange: (String) -> Unit
) {
    var autoScroll by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1.2f) }
    val scrollState = rememberScrollState()

    LaunchedEffect(autoScroll, speed) {
        while (isActive && autoScroll) {
            val next = (scrollState.value + (speed * 2.5f).toInt()).coerceAtMost(scrollState.maxValue)
            scrollState.scrollTo(next)
            if (next >= scrollState.maxValue) autoScroll = false
            delay(32L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Teleprompter", style = MaterialTheme.typography.titleMedium, color = NexCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { autoScroll = !autoScroll },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (autoScroll) NexPurple else NexCyan,
                        contentColor = if (autoScroll) NexTextPrimary else NexBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Icon(
                        if (autoScroll) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (autoScroll) "Pause" else "Scroll", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Speed", style = MaterialTheme.typography.bodySmall, color = NexTextSecondary)
            Slider(
                value = speed,
                onValueChange = { speed = it },
                valueRange = 0.5f..4.0f,
                colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan),
                modifier = Modifier.weight(1f)
            )
        }

        Surface(
            color = NexBlack,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, NexBorder),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(12.dp)
            ) {
                BasicTextField(
                    value = scriptText,
                    onValueChange = onScriptChange,
                    textStyle = TextStyle(
                        color = NexTextPrimary,
                        fontSize = 17.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(NexCyan),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun SpatialVirtualKeyboardApp(
    bufferText: String,
    onInsertChar: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onCopyBuffer: () -> Unit,
    onVoiceInput: () -> Unit = {},
    onSendToBrowser: (String) -> Unit = {}
) {
    var caps by remember { mutableStateOf(false) }
    var showEmoji by remember { mutableStateOf(false) }
    var kbLangIdx by remember { mutableIntStateOf(0) }
    val kbLangs = listOf("EN", "BN", "ES", "HI", "AR")
    val activeLang = kbLangs[kbLangIdx]

    val currentWord = remember(bufferText) {
        bufferText.substringAfterLast(' ').substringAfterLast('\n').lowercase()
    }
    val dictionary = remember {
        listOf(
            "youtube", "nexvr", "vr", "cinema", "video", "browser", "google", "movie",
            "search", "hello", "world", "games", "settings", "space", "zombie", "katana",
            "watch", "open", "music", "galaxy", "sunset", "venice", "compass", "please", "thank"
        )
    }
    val suggestions = remember(currentWord, activeLang) {
        if (currentWord.isBlank()) {
            listOf("YouTube", "Google", "VR 360", "Cinema", "Hello")
        } else {
            val matches = dictionary.filter { it.startsWith(currentWord) && it != currentWord }.take(4)
            matches.ifEmpty { listOf(currentWord, "$currentWord vr", "360", "video") }
        }
    }

    val rows = remember(activeLang) {
        when (activeLang) {
            "BN" -> listOf(
                listOf("অ", "আ", "ই", "উ", "এ", "ও", "ক", "খ", "গ", "চ"),
                listOf("ত", "থ", "দ", "ন", "প", "ব", "ভ", "ম", "র"),
                listOf("ল", "শ", "স", "হ", "া", "ি", "ু", "ে", "ো")
            )
            "HI" -> listOf(
                listOf("अ", "आ", "इ", "उ", "क", "ख", "ग", "च", "ज", "त"),
                listOf("द", "न", "प", "ब", "म", "य", "र", "ल", "व"),
                listOf("श", "स", "ह", "ा", "ि", "ु", "े", "ो", "।")
            )
            "AR" -> listOf(
                listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح"),
                listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م"),
                listOf("ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز")
            )
            else -> listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("z", "x", "c", "v", "b", "n", "m", ".", ",")
            )
        }
    }
    val emojis = remember { listOf("😀", "😎", "🔥", "❤️", "👍", "🎉", "🚀", "🎮", "🎬", "✨", "🌟", "👋") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Text preview + Voice Mic + Send
        Surface(
            color = NexBlack,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = bufferText.ifEmpty { "Type, speak, or pick suggestions..." },
                    color = if (bufferText.isEmpty()) NexTextMuted else NexTextPrimary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onVoiceInput, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Voice Mic", tint = NexCyan, modifier = Modifier.size(15.dp))
                }
                IconButton(
                    onClick = { if (bufferText.isNotBlank()) onSendToBrowser(bufferText.trim()) },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(Icons.Rounded.Send, contentDescription = "Search/Send", tint = NexPurple, modifier = Modifier.size(14.dp))
                }
                OutlinedButton(
                    onClick = onCopyBuffer,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(22.dp)
                ) {
                    Text("Copy", fontSize = 9.sp, color = NexCyan)
                }
                OutlinedButton(
                    onClick = onClear,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(22.dp)
                ) {
                    Text("Clr", fontSize = 9.sp, color = NexTextSecondary)
                }
            }
        }

        // Word Suggestions Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            suggestions.forEach { word ->
                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val completion = if (currentWord.isNotBlank() && word.lowercase().startsWith(currentWord)) {
                                word.drop(currentWord.length) + " "
                            } else {
                                "$word "
                            }
                            onInsertChar(completion)
                        }
                ) {
                    Text(
                        text = word,
                        fontSize = 10.sp,
                        color = NexCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        if (showEmoji) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(2.4f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                emojis.forEach { em ->
                    Surface(
                        color = NexSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NexBorder),
                        modifier = Modifier
                            .size(40.dp)
                            .clickable { onInsertChar(em) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(em, fontSize = 20.sp)
                        }
                    }
                }
            }
        } else {
            // Curved 3D key rows
            rows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val mid = (row.size - 1) * 0.5f
                    row.forEachIndexed { colIdx, ch ->
                        val label = if (caps && activeLang in listOf("EN", "ES")) ch.uppercase() else ch
                        val normOffset = if (mid > 0f) (colIdx - mid) / mid else 0f
                        Surface(
                            color = NexSurfaceElevated.copy(alpha = 0.90f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.30f)),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .graphicsLayer {
                                    rotationY = -normOffset * 8f
                                    translationY = normOffset * normOffset * 3f
                                }
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onInsertChar(label) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, color = NexTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Bottom curved control bar: Lang / Shift / Emoji / Space / Enter / Backspace
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                color = NexSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, NexCyan.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxSize()
                    .clickable { kbLangIdx = (kbLangIdx + 1) % kbLangs.size }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Language, contentDescription = "Language", tint = NexCyan, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(2.dp))
                    Text(activeLang, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = NexCyan)
                }
            }
            Surface(
                color = if (caps) NexCyan.copy(alpha = 0.25f) else NexSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (caps) NexCyan else NexBorder),
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxSize()
                    .clickable { caps = !caps }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("SHIFT", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = NexCyan)
                }
            }
            Surface(
                color = if (showEmoji) NexPurple.copy(alpha = 0.28f) else NexSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (showEmoji) NexPurple else NexBorder),
                modifier = Modifier
                    .weight(0.75f)
                    .fillMaxSize()
                    .clickable { showEmoji = !showEmoji }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.EmojiEmotions, contentDescription = "Emoji", tint = Color(0xFFFACC15), modifier = Modifier.size(16.dp))
                }
            }
            Surface(
                color = NexSurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, NexBorder),
                modifier = Modifier
                    .weight(2.2f)
                    .fillMaxSize()
                    .clickable { onInsertChar(" ") }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("SPACE", fontSize = 9.5.sp, color = NexTextSecondary)
                }
            }
            Surface(
                color = NexSurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, NexPurple.copy(alpha = 0.45f)),
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxSize()
                    .clickable { onInsertChar("\n") }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("ENTER", fontSize = 9.sp, color = NexPurple, fontWeight = FontWeight.Bold)
                }
            }
            Surface(
                color = NexSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, NexBorder),
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxSize()
                    .clickable(onClick = onBackspace)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = NexTextPrimary, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
fun SpatialClockApp() {
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    var stopwatchMs by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val tFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val dFmt = SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault())
        while (isActive) {
            val now = Date()
            timeText = tFmt.format(now)
            dateText = dFmt.format(now)
            delay(500L)
        }
    }

    LaunchedEffect(running) {
        while (isActive && running) {
            delay(100L)
            stopwatchMs += 100L
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Text(timeText, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = NexTextPrimary)
        Text(dateText, style = MaterialTheme.typography.bodyMedium, color = NexCyan)

        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, NexBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val secs = stopwatchMs / 1000
                val tenths = (stopwatchMs % 1000) / 100
                Text(
                    text = String.format(Locale.US, "%02d:%02d.%d", secs / 60, secs % 60, tenths),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = NexPurple
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { running = !running },
                        colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text(if (running) "Stop" else "Start", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { running = false; stopwatchMs = 0L },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("Reset", fontSize = 11.sp, color = NexTextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun SpatialMagnifierApp(
    settings: NexVrSettings,
    onUpdateZoom: (Float) -> Unit,
    onUpdateBrightness: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = NexCyan)
            Text("Digital Rear-Camera Magnifier", style = MaterialTheme.typography.titleMedium, color = NexCyan)
        }
        Text(
            "Adjust optical zoom & brightness of your live rear-camera passthrough to read small text or inspect close objects.",
            style = MaterialTheme.typography.bodySmall,
            color = NexTextSecondary
        )
        Text("Zoom: ${String.format(Locale.US, "%.2fx", settings.passthroughZoom)}", color = NexTextPrimary, fontSize = 13.sp)
        Slider(
            value = settings.passthroughZoom,
            onValueChange = onUpdateZoom,
            valueRange = 0.85f..1.6f,
            colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan)
        )
        Text("Brightness Boost: ${(settings.passthroughBrightness * 100).toInt()}%", color = NexTextPrimary, fontSize = 13.sp)
        Slider(
            value = settings.passthroughBrightness,
            onValueChange = onUpdateBrightness,
            valueRange = 0.6f..1.5f,
            colors = SliderDefaults.colors(thumbColor = NexPurple, activeTrackColor = NexPurple)
        )
        OutlinedButton(
            onClick = { onUpdateZoom(1.0f); onUpdateBrightness(1.0f) },
            border = BorderStroke(1.dp, NexCyan)
        ) {
            Text("Reset 1.0x", color = NexCyan)
        }
    }
}

// Scene Picker is now implemented in SpatialUtilitiesExtended.kt via SpatialCircularScenePicker.

@Composable
fun SpatialClipboardApp() {
    val context = LocalContext.current
    val cm = remember { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    val history = remember { mutableStateListOf<String>() }
    var currentClip by remember { mutableStateOf("") }

    fun refreshClip() {
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        currentClip = text
        if (text.isNotBlank() && text !in history) {
            history.add(0, text)
        }
    }

    LaunchedEffect(Unit) { refreshClip() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Clipboard Manager", style = MaterialTheme.typography.titleMedium, color = NexCyan)
            OutlinedButton(
                onClick = { refreshClip() },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(26.dp)
            ) {
                Text("Refresh", fontSize = 10.sp, color = NexCyan)
            }
        }

        Surface(
            color = NexBlack,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, NexBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = currentClip.ifBlank { "Clipboard is empty." },
                color = NexTextPrimary,
                fontSize = 12.sp,
                modifier = Modifier.padding(10.dp)
            )
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(history) { entry ->
                Surface(
                    color = NexSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            cm.setPrimaryClip(ClipData.newPlainText("NEXVR", entry))
                            currentClip = entry
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(entry, color = NexTextSecondary, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = NexCyan, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun SpatialTranslateApp(
    translateSession: SpatialWebSession,
    isMirrorEye: Boolean
) {
    var offlineMode by remember { mutableStateOf(false) }
    var targetLang by remember { mutableStateOf("BN") }
    var query by remember { mutableStateOf("") }

    val offlinePhrasebook = remember {
        listOf(
            Triple("Hello", "হ্যালো (Hyalo)", "Hola / नमस्ते / مرحبا"),
            Triple("How are you?", "কেমন আছেন? (Kemon achen?)", "¿Cómo estás? / कैसे हैं? / كيف حالك؟"),
            Triple("Thank you", "ধন্যবাদ (Dhonnobad)", "Gracias / धन्यवाद / شكرا"),
            Triple("Yes / No", "হ্যাঁ / না (Ha / Na)", "Sí / No"),
            Triple("Open Menu", "মেনু খুলুন", "Abrir menú"),
            Triple("Watch Cinema", "সিনেমা দেখুন", "Ver cine"),
            Triple("Move Window", "জানালা সরান", "Mover ventana"),
            Triple("Settings", "সেটিংস", "Ajustes / सेटिंग्स / الإعدادات"),
            Triple("Zoom In / Out", "বড় / ছোট করুন", "Acercar / Alejar"),
            Triple("Exit VR", "ভিআর থেকে বের হন", "Salir de VR")
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NexSurfaceElevated)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                "EN→BN" to "https://translate.google.com/?sl=en&tl=bn",
                "EN→ES" to "https://translate.google.com/?sl=en&tl=es",
                "EN→HI" to "https://translate.google.com/?sl=en&tl=hi",
                "EN→AR" to "https://translate.google.com/?sl=en&tl=ar"
            ).forEach { (label, url) ->
                Surface(
                    color = if (!offlineMode) NexBlack else NexSurface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, NexBorder),
                    modifier = Modifier.clickable {
                        offlineMode = false
                        targetLang = label.takeLast(2)
                        translateSession.load(url)
                    }
                ) {
                    Text(label, color = NexCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                }
            }
            Surface(
                color = if (offlineMode) NexPurple.copy(alpha = 0.28f) else NexBlack,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (offlineMode) NexPurple else NexBorder),
                modifier = Modifier.clickable { offlineMode = !offlineMode }
            ) {
                Text(
                    if (offlineMode) "Web" else "Offline",
                    color = NexPurple,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                )
            }
        }

        if (offlineMode) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = NexBlack,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, NexBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = NexTextPrimary, fontSize = 12.sp),
                        cursorBrush = SolidColor(NexCyan),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                val filtered = offlinePhrasebook.filter {
                    query.isBlank() || it.first.contains(query, ignoreCase = true) ||
                        it.second.contains(query, ignoreCase = true)
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(filtered) { (en, bn, multi) ->
                        Surface(
                            color = NexSurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, NexBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(en, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NexCyan)
                                Text(if (targetLang == "BN") bn else "$bn  •  $multi", fontSize = 10.sp, color = NexTextPrimary)
                            }
                        }
                    }
                }
            }
        } else {
            SpatialWebViewport(
                session = translateSession,
                isMirrorEye = isMirrorEye,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
fun SpatialControlsPanel(
    settings: NexVrSettings,
    onRecenter: () -> Unit,
    onUpdate: ((SettingsMutator) -> Unit) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Quick Spatial Controls", style = MaterialTheme.typography.titleMedium, color = NexCyan)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("VR Split-Screen", color = NexTextPrimary, fontSize = 13.sp)
            Switch(
                checked = settings.vrModeEnabled,
                onCheckedChange = { v -> onUpdate { it.setVrMode(v) } },
                colors = SwitchDefaults.colors(checkedThumbColor = NexBlack, checkedTrackColor = NexCyan)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Pointer Visibility", color = NexTextPrimary, fontSize = 13.sp)
            Switch(
                checked = settings.pointerVisible,
                onCheckedChange = { v -> onUpdate { it.setPointerVisible(v) } },
                colors = SwitchDefaults.colors(checkedThumbColor = NexBlack, checkedTrackColor = NexCyan)
            )
        }
        Text("Window Distance: ${String.format(Locale.US, "%.2f m", settings.windowDistanceMeters)}", color = NexTextSecondary, fontSize = 12.sp)
        Slider(
            value = settings.windowDistanceMeters,
            onValueChange = { v -> onUpdate { it.setWindowDistance(v) } },
            valueRange = 1.1f..3.0f,
            colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan)
        )
        Text("Window Scale: ${(settings.windowScale * 100).toInt()}%", color = NexTextSecondary, fontSize = 12.sp)
        Slider(
            value = settings.windowScale,
            onValueChange = { v -> onUpdate { it.setWindowScale(v) } },
            valueRange = 0.60f..1.15f,
            colors = SliderDefaults.colors(thumbColor = NexPurple, activeTrackColor = NexPurple)
        )
        Text("IPD Eye Separation: ${settings.ipdMm.toInt()} mm", color = NexTextSecondary, fontSize = 12.sp)
        Slider(
            value = settings.ipdMm,
            onValueChange = { v -> onUpdate { it.setIpdMm(v) } },
            valueRange = 55f..75f,
            colors = SliderDefaults.colors(thumbColor = NexCyan, activeTrackColor = NexCyan)
        )
        Text("Horizontal Stereo Convergence: ${String.format(Locale.US, "%+.3f", settings.uiConvergenceOffset)}", color = NexTextSecondary, fontSize = 12.sp)
        Slider(
            value = settings.uiConvergenceOffset,
            onValueChange = { v -> onUpdate { it.setUiConvergence(v) } },
            valueRange = -0.08f..0.08f,
            colors = SliderDefaults.colors(thumbColor = NexPurple, activeTrackColor = NexPurple)
        )
        OutlinedButton(onClick = onRecenter, border = BorderStroke(1.dp, NexCyan)) {
            Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = NexCyan, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Recenter Head View", color = NexCyan)
        }
    }
}

@Composable
fun SpatialRecordApp(
    isRecording: Boolean,
    recordingStatusMessage: String,
    onToggleRecording: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("VR Session Recorder", style = MaterialTheme.typography.titleMedium, color = NexCyan)
        Spacer(Modifier.height(8.dp))
        Text(
            recordingStatusMessage,
            style = MaterialTheme.typography.bodySmall,
            color = NexTextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onToggleRecording,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRecording) NexWarning else NexCyan,
                contentColor = NexBlack
            )
        ) {
            Text(if (isRecording) "Stop Recording" else "Start Screen Capture", fontWeight = FontWeight.Bold)
        }
    }
}
