package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.util.CoopExportUtil
import com.example.util.ReceiptPrintModel

@Composable
fun OfficialReceiptDialog(
  receipt: ReceiptPrintModel,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = DarkSurface,
    title = null,
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Card(
          colors = CardDefaults.cardColors(containerColor = DarkBackground),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, PrimaryGreenLight.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
        ) {
          Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // Official Emblem Logo
            SanaKishanLogo(size = 54.dp, elevation = 2.dp)
            Spacer(modifier = Modifier.height(6.dp))

            Text(
              text = receipt.coopName,
              color = PrimaryGreenLight,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
              textAlign = TextAlign.Center
            )
            Text(
              text = "${receipt.coopAddress}, Nepal",
              color = TextWhite,
              fontSize = 11.sp,
              textAlign = TextAlign.Center
            )
            Text(
              text = "Contact: ${receipt.contactInfo} | Regd. No: ${receipt.regNo}",
              color = TextGray,
              fontSize = 10.sp
            )

            Spacer(modifier = Modifier.height(8.dp))
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = Color(0xFF1B381B)
            ) {
              Text(
                text = receipt.type,
                color = GreenCredit,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
              )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Divider(color = DarkSurfaceVariant)
            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(text = "रसिद नं: ${receipt.receiptNo}", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
              Text(text = receipt.date, color = TextGray, fontSize = 11.sp)
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Member Info Box
            Card(colors = CardDefaults.cardColors(containerColor = DarkSurface), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(text = "सदस्यको नाम: ${receipt.memberName}", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(text = "सदस्यता नं: ${receipt.membershipNo} | मोबाइल: ${receipt.mobile}", color = TextGray, fontSize = 11.sp)
                Text(text = "ठेगाना: ${receipt.address}", color = TextGray, fontSize = 11.sp)
                Text(text = "विवरण: ${receipt.particulars}", color = PrimaryGreenLight, fontSize = 11.sp)
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Amount Box
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF122E12)), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "जम्मा रकम (Total Amount)", color = TextWhite.copy(alpha = 0.8f), fontSize = 11.sp)
                Text(
                  text = "रू %,.2f".format(receipt.amount),
                  color = GreenCredit,
                  fontSize = 22.sp,
                  fontWeight = FontWeight.ExtraBold
                )
                Text(
                  text = "अक्षरेपी: ${CoopExportUtil.numberToWords(receipt.amount)}",
                  color = TextWhite,
                  fontSize = 10.sp,
                  textAlign = TextAlign.Center
                )
              }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Dual Signatures: अध्यक्ष & कोषाध्यक्ष
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Divider(color = TextGray, modifier = Modifier.width(90.dp))
                Spacer(modifier = Modifier.height(3.dp))
                Text(text = "अध्यक्ष", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(text = receipt.presidentName, color = PrimaryGreenLight, fontSize = 10.sp)
              }

              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Divider(color = TextGray, modifier = Modifier.width(90.dp))
                Spacer(modifier = Modifier.height(3.dp))
                Text(text = "कोषाध्यक्ष", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(text = if (receipt.treasurerName.isNotBlank()) receipt.treasurerName else "—", color = PrimaryGreenLight, fontSize = 10.sp)
              }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = if (receipt.treasurerName.isNotBlank()) "प्रमाणित: अध्यक्ष (${receipt.presidentName}) • कोषाध्यक्ष (${receipt.treasurerName})" else "प्रमाणित: अध्यक्ष (${receipt.presidentName})",
              color = TextGray,
              fontSize = 10.sp,
              textAlign = TextAlign.Center
            )
          }
        }

        // WhatsApp, Image & PDF Action Buttons
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Button(
            onClick = { CoopExportUtil.shareReceiptToWhatsApp(context, receipt) },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).height(42.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
          ) {
            Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("WhatsApp", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }

          Button(
            onClick = { CoopExportUtil.shareReceiptAsImage(context, receipt) },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E5E2E)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).height(42.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
          ) {
            Icon(Icons.Default.Image, contentDescription = null, tint = TextWhite, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("Image", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }

          Button(
            onClick = { CoopExportUtil.downloadPdfFile(context, receipt) },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreenLight),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).height(42.dp),
            contentPadding = PaddingValues(horizontal = 4.dp)
          ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = TextWhite, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("PDF", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Done / Close", color = PrimaryGreenLight, fontWeight = FontWeight.Bold)
      }
    }
  )
}
