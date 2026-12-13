package br.com.pontopedagio.core;
import java.nio.charset.StandardCharsets;
import java.util.Set;
/** Input boundary for native sharing; does not certify approval by itself. */
public final class ShareDocument {
 private ShareDocument(){}
 public static final String WHATSAPP="com.whatsapp", BUSINESS="com.whatsapp.w4b";
 public static void validate(String name,byte[] pdf,String target){
  if(name==null||!name.matches("Controle_Pedagios_[0-9]{4}-[0-9]{2}-[0-9]{2}_[\\p{L}\\p{N}_-]+\\.pdf")||name.length()>180)throw new IllegalArgumentException("Nome inválido");
  if(pdf==null||pdf.length<20||pdf.length>20_000_000||!new String(pdf,0,5,StandardCharsets.US_ASCII).equals("%PDF-")||!new String(pdf,pdf.length-6,6,StandardCharsets.US_ASCII).equals("%%EOF\n"))throw new IllegalArgumentException("PDF inválido");
  if(target==null||!Set.of("",WHATSAPP,BUSINESS).contains(target))throw new IllegalArgumentException("Destino inválido");
 }
}
