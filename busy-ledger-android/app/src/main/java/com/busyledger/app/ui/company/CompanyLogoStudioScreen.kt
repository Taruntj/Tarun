package com.busyledger.app.ui.company

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.busyledger.app.data.remote.AiLogoProxyClient
import com.busyledger.app.data.remote.AiLogoRequest
import com.busyledger.app.data.remote.GeneratedLogoOption
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun CompanyLogoStudioScreen(
    initialBusinessName: String = "Apex Hardware & Electricals",
    onLogoSaved: (savedPath: String, whitePadding: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val proxyClient = remember { AiLogoProxyClient() }

    var businessName by remember { mutableStateOf(initialBusinessName) }
    var tagline by remember { mutableStateOf("Quality Tools & Industrial Supplies") }
    var industry by remember { mutableStateOf("Hardware") }
    var selectedStyle by remember { mutableStateOf("Minimalist") }
    var cropCircle by remember { mutableStateOf(false) }
    var whitePadding by remember { mutableStateOf(true) }

    var generatedOptions by remember { mutableStateOf<List<GeneratedLogoOption>>(emptyList()) }
    var selectedOption by remember { mutableStateOf<GeneratedLogoOption?>(null) }
    var uploadedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isGenerating by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openInputStream(it)?.use { stream ->
                uploadedBytes = stream.readBytes()
                selectedOption = null
            }
        }
    }

    val industries = listOf("Hardware", "Grocery", "Electronics", "Garments", "Pharma", "Services")
    val styles = listOf("Minimalist", "Emblem/Badge", "Modern Text/Monogram", "Geometric")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Company Logo Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Upload your own logo or generate 4 crisp options via our secure AI Logo Proxy.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Upload Custom Logo Section
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Upload Custom Logo (PNG/JPG/WebP)", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { imagePicker.launch("image/*") }) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Image")
                    }
                    FilterChip(selected = cropCircle, onClick = { cropCircle = !cropCircle }, label = { Text(if (cropCircle) "Circle Crop" else "Square Crop") })
                    FilterChip(selected = whitePadding, onClick = { whitePadding = !whitePadding }, label = { Text("A4 White Pad") })
                }
            }
        }

        // AI Logo Generator Section
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("2. Generate Logo with AI (Secure Proxy)", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = businessName,
                    onValueChange = { businessName = it },
                    label = { Text("Business Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text("Short Tagline (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Industry / Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(industries) { item ->
                        FilterChip(selected = industry == item, onClick = { industry = item }, label = { Text(item) })
                    }
                }

                Text("Style Preference", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(styles) { st ->
                        FilterChip(selected = selectedStyle == st, onClick = { selectedStyle = st }, label = { Text(st) })
                    }
                }

                Button(
                    onClick = {
                        isGenerating = true
                        scope.launch {
                            val res = proxyClient.generateLogos(
                                AiLogoRequest(businessName, tagline, industry, selectedStyle)
                            )
                            generatedOptions = res.getOrDefault(emptyList())
                            selectedOption = generatedOptions.firstOrNull()
                            uploadedBytes = null
                            isGenerating = false
                        }
                    },
                    enabled = businessName.isNotBlank() && !isGenerating,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isGenerating) "Generating 4 Logo Options..." else "Generate 4 Logo Options")
                }

                if (generatedOptions.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(generatedOptions) { opt ->
                            val bmp = remember(opt.pngBytes) {
                                BitmapFactory.decodeByteArray(opt.pngBytes, 0, opt.pngBytes.size)
                            }
                            val isSelected = selectedOption?.id == opt.id
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedOption = opt }
                                    .padding(8.dp)
                            ) {
                                bmp?.let {
                                    Image(
                                        bitmap = it.asImageBitmap(),
                                        contentDescription = opt.styleLabel,
                                        modifier = Modifier
                                            .size(92.dp)
                                            .background(Color.White)
                                            .padding(if (whitePadding) 8.dp else 0.dp)
                                            .clip(if (cropCircle) CircleShape else RoundedCornerShape(8.dp))
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(opt.styleLabel, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        val activeBytes = uploadedBytes ?: selectedOption?.pngBytes
        if (activeBytes != null) {
            Button(
                onClick = {
                    val dir = File(context.filesDir, "company_assets").apply { mkdirs() }
                    val file = File(dir, "company_logo.png")
                    file.writeBytes(activeBytes)
                    savedBanner = "Logo saved to company profile & included in encrypted backups."
                    onLogoSaved(file.absolutePath, whitePadding)
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Save Logo to Company Profile")
            }
        }

        savedBanner?.let {
            Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
