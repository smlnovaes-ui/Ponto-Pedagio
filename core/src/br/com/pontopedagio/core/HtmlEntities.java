package br.com.pontopedagio.core;
import java.util.*;
import java.util.regex.*;
/** Decode text entities only after HTML structure was removed. Do not reinterpret markup. */
final class HtmlEntities {
 private HtmlEntities(){}
 private static final Map<String,String> NAMED=new HashMap<>();
 static {
  String[] keys={"aacute","agrave","acirc","atilde","eacute","ecirc","iacute","oacute","ocirc","otilde","uacute","uuml","ccedil"};
  String letters="áàâãéêíóôõúüç";
  for(int i=0;i<keys.length;i++){String v=letters.substring(i,i+1);NAMED.put(keys[i],v);NAMED.put(Character.toUpperCase(keys[i].charAt(0))+keys[i].substring(1),v.toUpperCase(Locale.ROOT));}
  NAMED.put("ordm","º");NAMED.put("deg","°");NAMED.put("nbsp"," ");NAMED.put("amp","&");
 }
 static String decode(String text){
  var m=Pattern.compile("&(#(?:[0-9]{1,7}|[xX][0-9a-fA-F]{1,6})|[A-Za-z]{2,12});").matcher(text);
  var out=new StringBuffer();
  while(m.find()){
   String k=m.group(1),v=NAMED.get(k);
   if(k.startsWith("#"))try{int n=k.length()>2&&(k.charAt(1)=='x'||k.charAt(1)=='X')?Integer.parseInt(k.substring(2),16):Integer.parseInt(k.substring(1));if(Character.isValidCodePoint(n)&&n>=32&&!(n>=0xD800&&n<=0xDFFF))v=new String(Character.toChars(n));}catch(IllegalArgumentException ignored){}
   m.appendReplacement(out,Matcher.quoteReplacement(v==null?m.group():v));
  }
  return m.appendTail(out).toString();
 }
}
