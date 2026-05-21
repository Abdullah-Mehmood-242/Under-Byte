package com.madirwx.underbyte.ui.screens.chat

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.madirwx.underbyte.ui.theme.UnderByteGreen
import com.madirwx.underbyte.utils.SteganographyHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplyStagnoScreen(
    imageUri: Uri,
    onBackClick: () -> Unit,
    /** Called with the output PNG file URI after encoding is done */
    onApplyDone: (Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var secretText by remember { mutableStateOf("") }
    var isEncoding by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successMsg by remember { mutableStateOf<String?>(null) }
    /** -1 = not measured yet; 0 = too small; >0 = capacity in UTF-8 bytes */
    var maxSecretUtf8Bytes by remember(imageUri) { mutableIntStateOf(-1) }
    var maxSecretCharsHint by remember(imageUri) { mutableIntStateOf(0) }

    LaunchedEffect(imageUri) {
        maxSecretUtf8Bytes = -1
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(imageUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        }
        val w = opts.outWidth
        val h = opts.outHeight
        maxSecretUtf8Bytes = SteganographyHelper.maxHiddenUtf8BytesForDimensions(w, h)
        maxSecretCharsHint = SteganographyHelper.maxHiddenCharsHintForDimensions(w, h)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hide Secret Message", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // ── Image Preview ──────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(Color.Black)
            ) {
                Image(
                    painter = rememberAsyncImagePainter(imageUri),
                    contentDescription = "Selected Image",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
                // Steganography watermark icon overlay
                Surface(
                    color = Color.Black.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null,
                            tint = UnderByteGreen, modifier = Modifier.size(14.dp))
                        Text("LSB Steganography", color = Color.White,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ── Secret Message Input ───────────────────────────────────────
            Column(modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)) {

                Text(
                    text = "Secret Message",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Your message will be hidden inside the image using LSB steganography. Only Under Byte can reveal it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                if (maxSecretUtf8Bytes > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "This image can hide up to $maxSecretUtf8Bytes bytes (~$maxSecretCharsHint characters if you use emoji). Longer text needs a larger image.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                    )
                } else if (maxSecretUtf8Bytes == 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "This image is too small to hide any message.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = secretText,
                    onValueChange = { new ->
                        errorMsg = null
                        val cap = if (maxSecretUtf8Bytes < 0) Int.MAX_VALUE else maxSecretUtf8Bytes
                        secretText = SteganographyHelper.truncateUtf8ToByteLimit(new, cap)
                    },
                    placeholder = { Text("Enter your secret message…") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp),
                    shape = RoundedCornerShape(16.dp),
                    maxLines = 6,
                    isError = errorMsg != null,
                    supportingText = {
                        Column {
                            if (errorMsg != null) Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
                            if (maxSecretUtf8Bytes > 0) {
                                val used = secretText.toByteArray(Charsets.UTF_8).size
                                Text(
                                    "$used / $maxSecretUtf8Bytes bytes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                                )
                            } else if (maxSecretUtf8Bytes < 0) {
                                Text(
                                    "Measuring image capacity…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = UnderByteGreen,
                        cursorColor = UnderByteGreen,
                    )
                )

                Spacer(modifier = Modifier.height(20.dp))

                // ── Apply Button ───────────────────────────────────────────
                Button(
                    onClick = {
                        val trimmed = secretText.trim()
                        if (trimmed.isBlank()) {
                            errorMsg = "Please enter a secret message"
                            return@Button
                        }
                        if (trimmed.toByteArray(Charsets.UTF_8).size > maxSecretUtf8Bytes) {
                            errorMsg = "Message is too long for this image."
                            return@Button
                        }
                        isEncoding = true
                        errorMsg = null

                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val stream: InputStream? =
                                        context.contentResolver.openInputStream(imageUri)
                                    val sourceBitmap = BitmapFactory.decodeStream(stream)
                                    stream?.close()
                                    requireNotNull(sourceBitmap) { "Could not decode image" }

                                    val outFile = File(
                                        context.cacheDir,
                                        "stagno_${System.currentTimeMillis()}.png"
                                    )
                                    SteganographyHelper.encodeToFile(sourceBitmap, trimmed, outFile)
                                        ?: error("Image is too small for this message, or encoding failed. Try a larger image or shorter text.")

                                    androidx.core.content.FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.provider",
                                        outFile
                                    )
                                }
                            }
                            isEncoding = false

                            result.onSuccess { uri ->
                                successMsg = "Message hidden successfully!"
                                kotlinx.coroutines.delay(600)
                                onApplyDone(uri)
                            }.onFailure { e ->
                                errorMsg = e.message ?: "Encoding failed"
                            }
                        }
                    },
                    enabled = !isEncoding && secretText.isNotBlank() && maxSecretUtf8Bytes > 0 && maxSecretUtf8Bytes != -1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = UnderByteGreen)
                ) {
                    if (isEncoding) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Hiding message…", color = Color.White, fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(Icons.Default.Lock, contentDescription = null,
                            tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Apply & Preview", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Success animation
                AnimatedVisibility(visible = successMsg != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null,
                            tint = UnderByteGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(successMsg ?: "", color = UnderByteGreen,
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
