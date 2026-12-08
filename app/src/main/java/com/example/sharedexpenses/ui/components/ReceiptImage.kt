package com.example.sharedexpenses.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.sharedexpenses.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface ReceiptLoad {
    data object Loading : ReceiptLoad
    data object Missing : ReceiptLoad
    data class Loaded(val image: ImageBitmap) : ReceiptLoad
}

/** F08: shows a receipt photo from app storage. Decoded off the main thread and scaled down. */
@Composable
fun ReceiptImage(path: String, modifier: Modifier = Modifier) {
    val load by produceState<ReceiptLoad>(ReceiptLoad.Loading, path) {
        value = withContext(Dispatchers.IO) { decodeScaled(path)?.let { ReceiptLoad.Loaded(it) } ?: ReceiptLoad.Missing }
    }
    when (val state = load) {
        ReceiptLoad.Loading -> Text(stringResource(R.string.loading_receipt))
        ReceiptLoad.Missing -> Text(stringResource(R.string.receipt_missing), color = MaterialTheme.colorScheme.error)
        is ReceiptLoad.Loaded -> Image(
            bitmap = state.image,
            contentDescription = stringResource(R.string.receipt),
            contentScale = ContentScale.Fit,
            modifier = modifier.fillMaxWidth().heightIn(max = 360.dp),
        )
    }
}

/** Reads only every n-th pixel of big photos so a 12 MP image does not fill the memory. */
private fun decodeScaled(path: String, maxSize: Int = 1280): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxSize || bounds.outHeight / (sample * 2) >= maxSize) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}
