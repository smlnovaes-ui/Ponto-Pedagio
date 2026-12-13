package br.com.pontopedagio.app;
import android.content.Context;
import android.net.Uri;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import com.google.android.gms.tasks.Tasks;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Bounded, local-only import. Never modifies the selected original. */
final class LocalDocumentReader {
 static String read(Context context,Uri uri)throws Exception{
  File copy=File.createTempFile("import-", ".tmp",context.getCacheDir());
  try{
   try(InputStream in=context.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(copy)){
    if(in==null)throw new IOException("Arquivo indisponível");byte[] buf=new byte[8192];int n;long size=0;
    while((n=in.read(buf))!=-1){size+=n;if(size>20*1024*1024)throw new IOException("Arquivo extenso");out.write(buf,0,n);}
   }
   String mime=context.getContentResolver().getType(uri);
   if("application/pdf".equals(mime)){
    PDFBoxResourceLoader.init(context.getApplicationContext());
    java.util.List<String> pages=new java.util.ArrayList<>();
    try(PDDocument pdf=PDDocument.load(copy)){
     if(pdf.getNumberOfPages()>30)throw new IOException("Muitas páginas");
     PDFTextStripper stripper=new PDFTextStripper();stripper.setSortByPosition(true);
     for(int i=1;i<=pdf.getNumberOfPages();i++){stripper.setStartPage(i);stripper.setEndPage(i);pages.add(stripper.getText(pdf));}
     if(pages.stream().noneMatch(String::isBlank))return String.join("\n",pages);
    }
    try(PdfRenderer renderer=new PdfRenderer(ParcelFileDescriptor.open(copy,ParcelFileDescriptor.MODE_READ_ONLY))){
     StringBuilder result=new StringBuilder();
     for(int i=0;i<renderer.getPageCount();i++){if(!pages.get(i).isBlank()){result.append(pages.get(i)).append('\n');continue;}try(PdfRenderer.Page page=renderer.openPage(i)){
      double scale=1800.0/Math.max(page.getWidth(),page.getHeight());
      Bitmap b=Bitmap.createBitmap(Math.max(1,(int)(page.getWidth()*scale)),Math.max(1,(int)(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);
      try{b.eraseColor(Color.WHITE);page.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);result.append(ocr(b)).append('\n');}finally{b.recycle();}
     }}
     return result.toString();
    }
   }
   if(mime!=null&&mime.startsWith("image/")){
    BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(copy.getPath(),o);
    o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>3000)o.inSampleSize*=2;
    o.inJustDecodeBounds=false;Bitmap b=BitmapFactory.decodeFile(copy.getPath(),o);if(b==null)throw new IOException("Imagem inválida");try{return ocr(b);}finally{b.recycle();}
   }
   if("text/plain".equals(mime)&&copy.length()<=400000){try(InputStream in=new FileInputStream(copy)){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);return new String(out.toByteArray(),StandardCharsets.UTF_8);}}
   throw new IOException("Formato não suportado");
  }finally{copy.delete();}
 }
 private static String ocr(Bitmap b)throws Exception{
  try(var recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)){
   return Tasks.await(recognizer.process(InputImage.fromBitmap(b,0)),45,TimeUnit.SECONDS).getText();
  }
 }
}
