package com.group20.shield.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.group20.shield.ShieldViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** PDF viewing stays in SHIELD and does not require another app or network service. */
@Composable fun PdfScreen(vm:ShieldViewModel){
 var page by remember { mutableStateOf(0) }
 var pages by remember { mutableStateOf(0) }
 var image by remember { mutableStateOf<Bitmap?>(null) }
 var failure by remember { mutableStateOf<String?>(null) }
 val file=vm.openedPdf
 LaunchedEffect(file,page){
  if(file==null)return@LaunchedEffect
  failure=null
  try {
   val rendered=withContext(Dispatchers.IO){
    PdfRenderer(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
     val count=renderer.pageCount
     renderer.openPage(page.coerceIn(0,count-1)).use { p ->
      val width=1080;val height=(width.toFloat()*p.height/p.width).toInt().coerceIn(1,2400)
      val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
      bitmap.eraseColor(android.graphics.Color.WHITE)
      p.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
      count to bitmap
     }
    }
   }
   pages=rendered.first;image=rendered.second
  }catch(e:Exception){failure="This PDF could not be opened. Password-protected or damaged files may not be supported."}
 }
 Page {
  TopBar("Document viewer",onBack={vm.backToHome()})
  failure?.let { Text(it,color=ShieldColors.Red) }
  Text("Page ${page+1} of ${if(pages>0)pages else "…"}",color=ShieldColors.Muted)
  Row {
   TextButton(onClick={page--},enabled=page>0){Text("Previous page")}
   TextButton(onClick={page++},enabled=page+1<pages){Text("Next page")}
  }
  image?.let{Image(it.asImageBitmap(),contentDescription="PDF page ${page+1}",modifier=Modifier.fillMaxWidth().heightIn(min=200.dp))}
  Feedback(vm)
 }
}
