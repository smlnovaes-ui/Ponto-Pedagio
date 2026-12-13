package br.com.pontopedagio.app;
import android.content.*;
import android.net.Uri;
import androidx.core.content.FileProvider;
import java.io.*;
import java.nio.file.*;
/** Only a confirmed, generated document is staged. The recipient is always chosen by the driver. */
final class ReportShare {
 private ReportShare(){}
 static void open(Context context,String name,byte[] pdf,String target)throws IOException{
  br.com.pontopedagio.core.ShareDocument.validate(name,pdf,target);
  File root=new File(context.getCacheDir(),"approved-reports");
  if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cache indisponível");
  // Old temporary files only; never remove a freshly shared attachment.
  File[] old=root.listFiles();long cutoff=System.currentTimeMillis()-7L*24*60*60*1000;
  if(old!=null)for(File dir:old)if(dir.isDirectory()&&dir.lastModified()<cutoff){File[] files=dir.listFiles();if(files!=null)for(File file:files)if(file.isFile())file.delete();dir.delete();}
  File dir=Files.createTempDirectory(root.toPath(),"report-").toFile();File file=new File(dir,name);
  try{try(var stream=new FileOutputStream(file)){stream.write(pdf);}
   Uri uri=FileProvider.getUriForFile(context,context.getPackageName()+".reports",file);
   Intent send=new Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,uri);
   send.setClipData(ClipData.newRawUri("Relatório PDF",uri));send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   if(!target.isEmpty())send.setPackage(target);
   context.startActivity(target.isEmpty()?Intent.createChooser(send,"Compartilhar relatório PDF"):send);
  }catch(IOException|RuntimeException e){file.delete();dir.delete();throw e;}
 }
}
