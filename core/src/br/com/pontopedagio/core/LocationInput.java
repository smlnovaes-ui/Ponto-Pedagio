package br.com.pontopedagio.core;
import java.net.*;
import java.util.*;
import java.util.regex.*;
/** Explicit coordinates from the supplied location, never current device location. */
public final class LocationInput {
 private LocationInput(){}
 private static final Pattern DMS=Pattern.compile("(?i)^(\\d{1,3})\\s*°\\s*(\\d{1,2})\\s*['′]\\s*(\\d{1,2}(?:[.,]\\d+)?)\\s*[\"″]\\s*([NS])\\s*[,; ]+\\s*(\\d{1,3})\\s*°\\s*(\\d{1,2})\\s*['′]\\s*(\\d{1,2}(?:[.,]\\d+)?)\\s*[\"″]\\s*([EW])$");
 private static final Pattern DEC=Pattern.compile("^(-?\\d{1,3}(?:\\.\\d+)?)\\s*[,; ]\\s*(-?\\d{1,3}(?:\\.\\d+)?)$");
 public static Optional<GeoRouteMatcher.Coordinate> coordinates(String input){
  if(input==null||input.length()>1000)return Optional.empty();
  String s=input.replace("*","").replaceFirst("^#+\\s*","").strip();
  if(s.startsWith("https://")){
   try{var u=URI.create(s);String h=u.getHost();if(h==null||u.getUserInfo()!=null)return Optional.empty();
    if(!Set.of("www.google.com","maps.google.com","google.com","www.google.com.br","www.waze.com","waze.com").contains(h.toLowerCase(Locale.ROOT)))return Optional.empty();
    String q=u.getRawQuery();if(q==null)return Optional.empty();
    String key=h.toLowerCase(Locale.ROOT).endsWith("waze.com")?"ll":"query";
    String found=null;for(String p:q.split("&")){int eq=p.indexOf('=');if(eq<0)continue;String k=p.substring(0,eq);if(k.equals(key)||(!key.equals("ll")&&k.equals("q"))){if(found!=null)return Optional.empty();found=URLDecoder.decode(p.substring(eq+1),java.nio.charset.StandardCharsets.UTF_8);}}
    if(found==null)return Optional.empty();s=found.strip();
   }catch(RuntimeException e){return Optional.empty();}
  }
  try{var plus=fullPlusCode(s);if(plus.isPresent())return plus;Matcher d=DMS.matcher(s);double lat,lon;
   if(d.matches()){lat=angle(d,1,90);lon=angle(d,5,180);}else{Matcher m=DEC.matcher(s);if(!m.matches())return Optional.empty();lat=Double.parseDouble(m.group(1));lon=Double.parseDouble(m.group(2));}
   if(lat< -34||lat>6||lon< -74||lon> -28)return Optional.empty();
   return Optional.of(new GeoRouteMatcher.Coordinate(lat,lon));
  }catch(RuntimeException e){return Optional.empty();}
 }
 /** Full Open Location Code only; short codes need a separately resolved locality. */
 private static Optional<GeoRouteMatcher.Coordinate> fullPlusCode(String raw){
  String code=raw.toUpperCase(Locale.ROOT);String alphabet="23456789CFGHJMPQRVWX";
  if(!code.matches("[23456789CFGHJMPQRVWX]{8}\\+[23456789CFGHJMPQRVWX]{2}"))return Optional.empty();
  String v=code.replace("+","");double lat=-90,lon=-180,step=20;
  for(int i=0;i<10;i+=2){lat+=alphabet.indexOf(v.charAt(i))*step;lon+=alphabet.indexOf(v.charAt(i+1))*step;if(i<8)step/=20;}
  lat+=step/2;lon+=step/2;
  if(lat< -34||lat>6||lon< -74||lon> -28)return Optional.empty();
  return Optional.of(new GeoRouteMatcher.Coordinate(lat,lon));
 }
 private static double angle(Matcher m,int i,int max){int deg=Integer.parseInt(m.group(i)),min=Integer.parseInt(m.group(i+1));double sec=Double.parseDouble(m.group(i+2).replace(',','.'));double v=deg+min/60.0+sec/3600.0;if(min>=60||sec>=60||v>max)throw new IllegalArgumentException();return "SW".contains(m.group(i+3).toUpperCase(Locale.ROOT))?-v:v;}
}
