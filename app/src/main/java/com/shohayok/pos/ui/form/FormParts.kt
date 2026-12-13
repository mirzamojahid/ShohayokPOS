package com.shohayok.pos.ui.form

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shohayok.pos.ui.components.PersonAvatar
import com.shohayok.pos.ui.components.bitmapToBase64
import com.shohayok.pos.ui.components.uriToBitmap
import com.shohayok.pos.ui.theme.Sk
import kotlinx.coroutines.delay

@Composable
fun SkField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String = "",
    modifier: Modifier = Modifier,
    hint: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    minLines: Int = 1,
    error: String? = null,
    labelContent: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    autoFocus: Boolean = false
) {
    val focus = remember { FocusRequester() }
    if (autoFocus) {
        LaunchedEffect(Unit) {
            delay(200)
            try { focus.requestFocus() } catch (e: Exception) { }
        }
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (labelContent != null) labelContent() else Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Sk.ink700)
            if (trailing != null) trailing()
        }
        Spacer(Modifier.height(6.dp))
        val ph: (@Composable () -> Unit)? = if (hint != null) { { Text(hint, color = Sk.ink400) } } else null
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().then(if (autoFocus) Modifier.focusRequester(focus) else Modifier),
            placeholder = ph,
            isError = error != null,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            singleLine = minLines == 1,
            minLines = minLines,
            maxLines = if (minLines == 1) 1 else 4,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Sk.brand500,
                unfocusedBorderColor = Sk.ink200,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                errorBorderColor = Sk.red
            )
        )
        if (error != null) Text(error, color = Sk.red, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
fun SkDotLabel(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Sk.ink700)
    }
}

@Composable
fun SkSamePhone(onClick: () -> Unit) {
    Text(
        "= মোবাইল নম্বর", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Sk.brand700,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 2.dp)
    )
}

/** WhatsApp / imo / Messenger বক্স */
@Composable
fun SkMessagingBox(
    phone: String,
    whatsapp: String, onWhatsapp: (String) -> Unit,
    imo: String, onImo: (String) -> Unit,
    messenger: String, onMessenger: (String) -> Unit,
    messengerHint: String = "যেমন: karim.bhai"
) {
    Column(
        Modifier.fillMaxWidth().border(1.dp, Sk.ink200, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row {
            Text("মেসেজিং অ্যাপ ", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Sk.ink700)
            Text("(ঐচ্ছিক)", fontSize = 12.sp, color = Sk.ink500)
        }
        SkField(whatsapp, onWhatsapp, hint = "০১৭XX-XXXXXX", keyboardType = KeyboardType.Phone,
            labelContent = { SkDotLabel(Sk.whatsapp, "WhatsApp নম্বর") },
            trailing = { SkSamePhone { onWhatsapp(phone) } })
        SkField(imo, onImo, hint = "০১৭XX-XXXXXX", keyboardType = KeyboardType.Phone,
            labelContent = { SkDotLabel(Sk.imo, "imo নম্বর") },
            trailing = { SkSamePhone { onImo(phone) } })
        SkField(messenger, onMessenger, hint = messengerHint,
            labelContent = { SkDotLabel(Sk.messenger, "Messenger (ইউজারনেম বা লিংক)") })
    }
}

/** ছবি: ক্যামেরা বা গ্যালারি */
@Composable
fun SkPhotoTile(
    photo: String,
    name: String,
    title: String,
    subtitle: String,
    onPicked: (String) -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    var chooser by remember { mutableStateOf(false) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) uriToBitmap(context, uri)?.let { onPicked(bitmapToBase64(it)) }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        if (bmp != null) onPicked(bitmapToBase64(bmp))
    }

    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Sk.ink50).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(88.dp)) {
            Box(
                Modifier.size(80.dp).clip(CircleShape).background(Color.White)
                    .border(1.dp, Sk.ink200, CircleShape).clickable { chooser = true },
                contentAlignment = Alignment.Center
            ) {
                if (photo.isEmpty()) Text("🖼️", fontSize = 30.sp) else PersonAvatar(name, photo, 80.dp)
            }
            Box(
                Modifier.align(Alignment.BottomEnd).size(34.dp).clip(CircleShape).background(Sk.brand600)
                    .border(3.dp, Sk.ink50, CircleShape).clickable { chooser = true },
                contentAlignment = Alignment.Center
            ) { Text("📷", fontSize = 15.sp) }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text("$title ", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Sk.ink800)
                Text("(ঐচ্ছিক)", fontSize = 13.sp, color = Sk.ink500)
            }
            Text(subtitle, fontSize = 12.sp, color = Sk.ink500)
            if (photo.isNotEmpty()) {
                Text("ছবি সরান", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Sk.red,
                    modifier = Modifier.clickable(onClick = onRemove).padding(top = 6.dp))
            }
        }
    }

    if (chooser) {
        AlertDialog(
            onDismissRequest = { chooser = false },
            title = { Text("ছবি নিন") },
            text = { Text("ক্যামেরা দিয়ে তুলবেন, নাকি গ্যালারি থেকে নেবেন?") },
            confirmButton = { TextButton(onClick = { chooser = false; camera.launch(null) }) { Text("📷 ক্যামেরা") } },
            dismissButton = { TextButton(onClick = { chooser = false; gallery.launch("image/*") }) { Text("🖼️ গ্যালারি") } }
        )
    }
}

/** হেডার + স্ক্রল বডি + স্থির ফুটারওয়ালা ফর্ম ডায়ালগ */
@Composable
fun SkFormDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    maxWidth: Dp = 520.dp,
    saveLabel: String = "সেভ করুন",
    footerLeading: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val maxH = minOf(720f, LocalConfiguration.current.screenHeightDp * 0.92f).dp
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(12.dp).widthIn(max = maxWidth).fillMaxWidth().heightIn(max = maxH),
            shape = RoundedCornerShape(24.dp),
            color = Color.White
        ) {
            Column {
                Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 16.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f).padding(top = 4.dp)) {
                        Text(title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Sk.ink900)
                        Text(subtitle, fontSize = 13.sp, color = Sk.ink500)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "বন্ধ", tint = Sk.ink500) }
                }
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    content = content
                )
                HorizontalDivider(color = Sk.ink100)
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (footerLeading != null) footerLeading()
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = onDismiss, shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) { Text("বাতিল", fontWeight = FontWeight.Bold, color = Sk.ink800) }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = onSave, shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Sk.brand600)
                    ) { Text(saveLabel, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
