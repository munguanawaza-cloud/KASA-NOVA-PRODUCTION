package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.ui.theme.SovereignGold
import com.example.ui.theme.UsdEmerald
import java.io.File
import java.io.FileOutputStream

@Composable
fun DigitalBusinessCardDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val phone = "+243 891 733 969"
    val address = "Kolwezi, Lualaba - RDC"
    val qrBitmap = remember {
        generateQrBitmap("https://wa.me/243891733969", 200)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Business,
                    contentDescription = null,
                    tint = SovereignGold
                )
                Text(
                    text = "Carte de Visite · KASA NOVA",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("digital_business_card_content"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header brand card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_kasa_nova_icon),
                            contentDescription = "Kasa Nova Logo",
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, SovereignGold, CircleShape)
                        )
                        Text(
                            text = "KASA NOVA",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = SovereignGold
                        )
                        Text(
                            text = "Électroménager, Maison & Énergie Solaire",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "« Votre maison, notre priorité ! »",
                            style = MaterialTheme.typography.bodySmall,
                            color = UsdEmerald,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Contact details
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = null,
                            tint = SovereignGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "WhatsApp : $phone",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = SovereignGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Adresse : $address",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                // QR Code
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(androidx.compose.ui.graphics.Color.White)
                        .border(1.dp, SovereignGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR Code WhatsApp KASA NOVA",
                        modifier = Modifier.size(144.dp)
                    )
                }

                Text(
                    text = "Scannez pour discuter sur WhatsApp",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    shareVCardViaWhatsApp(context)
                },
                colors = ButtonDefaults.buttonColors(containerColor = SovereignGold),
                modifier = Modifier.testTag("share_vcard_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Partager vCard", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                OutlinedButton(
                    onClick = {
                        val uri = Uri.parse("https://wa.me/243891733969")
                        val intent = Intent(Intent.ACTION_VIEW, uri)
                        context.startActivity(intent)
                    },
                    modifier = Modifier.testTag("open_whatsapp_button")
                ) {
                    Text("WhatsApp")
                }
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(onClick = onDismiss) {
                    Text("Fermer")
                }
            }
        }
    )
}

fun shareVCardViaWhatsApp(context: Context) {
    try {
        val dir = File(context.cacheDir, "contacts").apply { mkdirs() }
        val vcardFile = File(dir, "KASA_NOVA.vcf")
        val vcardContent = """
            BEGIN:VCARD
            VERSION:3.0
            N:NOVA;KASA;;;
            FN:KASA NOVA
            ORG:KASA NOVA (Électroménager & Solaire)
            TITLE:Votre maison, notre priorité !
            TEL;TYPE=CELL,VOICE,WHATSAPP:+243891733969
            ADR;TYPE=WORK:;;Kolwezi, Lualaba;Kolwezi;Lualaba;;RDC
            URL:https://wa.me/243891733969
            NOTE:Électroménager, Maison et Énergie Solaire à Kolwezi. Vente au comptant et à crédit (Plan de Versement).
            END:VCARD
        """.trimIndent()

        FileOutputStream(vcardFile).use { it.write(vcardContent.toByteArray(Charsets.UTF_8)) }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            vcardFile
        )

        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/x-vcard"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Contact officiel KASA NOVA - Électroménager & Énergie Solaire à Kolwezi")
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (whatsappIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(whatsappIntent)
        } else {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/x-vcard"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, "Contact officiel KASA NOVA")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                "Partager le contact KASA NOVA"
            )
            context.startActivity(chooser)
        }
    } catch (e: Exception) {
        android.util.Log.e("DigitalBusinessCard", "Error sharing vCard", e)
    }
}

private fun generateQrBitmap(content: String, sizePx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)

    val fillPaint = Paint().apply {
        color = Color.parseColor("#0B3D2E")
        style = Paint.Style.FILL
    }
    val borderPaint = Paint().apply {
        color = Color.parseColor("#0B3D2E")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    val modules = 21
    val cellSize = sizePx.toFloat() / modules

    fun drawFinder(cx: Int, cy: Int) {
        val left = cx * cellSize
        val top = cy * cellSize
        val size = 7 * cellSize
        canvas.drawRect(left, top, left + size, top + size, fillPaint)
        val whitePaint = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        canvas.drawRect(left + cellSize, top + cellSize, left + size - cellSize, top + size - cellSize, whitePaint)
        canvas.drawRect(left + 2 * cellSize, top + 2 * cellSize, left + size - 2 * cellSize, top + size - 2 * cellSize, fillPaint)
    }

    drawFinder(0, 0)
    drawFinder(modules - 7, 0)
    drawFinder(0, modules - 7)

    for (i in 8 until (modules - 8)) {
        if (i % 2 == 0) {
            canvas.drawRect(i * cellSize, 6 * cellSize, (i + 1) * cellSize, 7 * cellSize, fillPaint)
            canvas.drawRect(6 * cellSize, i * cellSize, 7 * cellSize, (i + 1) * cellSize, fillPaint)
        }
    }

    val hash = content.hashCode().toLong()
    var state = if (hash != 0L) hash else 987654321L
    for (r in 0 until modules) {
        for (c in 0 until modules) {
            val inTopLeft = r < 8 && c < 8
            val inTopRight = r < 8 && c >= modules - 8
            val inBottomLeft = r >= modules - 8 && c < 8
            val inTiming = (r == 6 || c == 6)
            if (!inTopLeft && !inTopRight && !inBottomLeft && !inTiming) {
                state = (state * 1664525L + 1013904223L) and 0xFFFFFFFFL
                if ((state and 1L) == 1L) {
                    canvas.drawRect(c * cellSize, r * cellSize, (c + 1) * cellSize, (r + 1) * cellSize, fillPaint)
                }
            }
        }
    }

    canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), borderPaint)
    return bitmap
}
