package com.qsc.battery.ui.more

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.qsc.battery.R
import com.qsc.battery.data.i18n.t
import com.qsc.battery.ui.design.charge.ChargeDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun DonateDialog(
    scope: CoroutineScope,
    onDismiss: () -> Unit,
    onMessage: suspend (String) -> Unit,
    show: Boolean = true,
) {
    val context = LocalContext.current
    val canSave = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    val savedText = t("android.more.donate_saved")
    val failedText = t("android.common.save_failed")
    val shareTitle = t("android.more.donate")
    ChargeDialog(
        show = show,
        title = t("android.more.donate"),
        summary = t("android.more.donate_dialog_body"),
        onDismissRequest = onDismiss,
        confirmText = if (canSave) t("android.more.donate_save") else t("android.more.donate_share"),
        onConfirm = {
            onDismiss()
            scope.launch {
                if (canSave) {
                    val ok = withContext(Dispatchers.IO) { DonateQr.saveToGallery(context) }
                    onMessage(if (ok) savedText else failedText)
                } else {
                    val intent = withContext(Dispatchers.IO) { DonateQr.shareIntent(context, shareTitle) }
                    if (intent == null) onMessage(failedText) else context.startActivity(intent)
                }
            }
        },
        dismissText = t("android.common.close"),
        onDismissAction = onDismiss,
    ) {
        Image(
            painter = painterResource(R.drawable.qsc_donate_qr),
            contentDescription = t("android.more.donate_qr_desc"),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White),
        )
    }
}

private object DonateQr {
    private const val FILE_NAME = "qsc_donate_qr.jpg"

    fun saveToGallery(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, FILE_NAME)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/QSC-Battery")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                context.resources.openRawResource(R.drawable.qsc_donate_qr).use { it.copyTo(out) }
            } ?: error("no output stream")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }.onFailure {
            resolver.delete(uri, null, null)
        }.isSuccess
    }

    fun shareIntent(context: Context, title: String): Intent? = runCatching {
        val file = File(context.cacheDir, FILE_NAME)
        context.resources.openRawResource(R.drawable.qsc_donate_qr).use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }.getOrNull()
}
