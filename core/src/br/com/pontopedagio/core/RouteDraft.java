package br.com.pontopedagio.core;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
/** Private, bounded checkpoint of selected route hypotheses, never of verified tolls. */
public final class RouteDraft {
 private RouteDraft(){}
 private static final int LIMIT=4_400_000,CHUNK=200_000;
 private static String key(Intake i){
  try{var md=MessageDigest.getInstance("SHA-256");
   for(var f:Nexus.Field.values()){byte[] b=i.value(f).getBytes(StandardCharsets.UTF_8);md.update(java.nio.ByteBuffer.allocate(4).putInt(b.length).array());md.update(b);}
   md.update(Objects.toString(i.tripEnd(),"").getBytes(StandardCharsets.UTF_8));
   return Base64.getEncoder().encodeToString(md.digest());
  }catch(Exception e){throw new IllegalStateException(e);}
 }
 private static void write(DataOutputStream out,OpenRouting.Geometry g)throws IOException{
  out.writeDouble(g.distanceMeters());out.writeDouble(g.durationSeconds());out.writeInt(g.points().size());
  for(var p:g.points()){out.writeDouble(p.lat());out.writeDouble(p.lon());}
 }
 private static OpenRouting.Geometry read(DataInputStream in)throws IOException{
  double d=in.readDouble(),t=in.readDouble();int n=in.readInt();
  if(n<2||n>100000||n>in.available()/16)throw new IOException("Geometria inválida");
  var pts=new ArrayList<GeoRouteMatcher.Coordinate>(n);for(int j=0;j<n;j++)pts.add(new GeoRouteMatcher.Coordinate(in.readDouble(),in.readDouble()));
  return new OpenRouting.Geometry(pts,d,t);
 }
 public static List<String> capture(Intake i){
  var ida=i.chosenRouteHypothesis();if(ida.isEmpty())return List.of();
  try{var bytes=new ByteArrayOutputStream();try(var out=new DataOutputStream(bytes)){out.writeInt(1);out.writeUTF(key(i));write(out,ida.get());var back=i.chosenReturnHypothesis();out.writeBoolean(back.isPresent());if(back.isPresent())write(out,back.get());}
   String encoded=Base64.getEncoder().encodeToString(bytes.toByteArray());if(encoded.length()>LIMIT)return List.of();
   var chunks=new ArrayList<String>();for(int n=0;n<encoded.length();n+=CHUNK)chunks.add(encoded.substring(n,Math.min(n+CHUNK,encoded.length())));return List.copyOf(chunks);
  }catch(IOException e){return List.of();}
 }
 public static boolean restore(Intake i,List<String> chunks){
  if(chunks==null||chunks.isEmpty()||chunks.size()>23)return false;
  long size=0;for(String c:chunks){if(c==null||c.length()>CHUNK)return false;size+=c.length();}if(size>LIMIT)return false;
  try(var in=new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(String.join("",chunks))))){
   if(in.readInt()!=1||!key(i).equals(in.readUTF()))return false;
   var ida=read(in);var back=in.readBoolean()?read(in):null;if(in.available()!=0||back!=null&&!i.value(Nexus.Field.RETURN).equals("Dirigindo"))return false;
   var request=i.beginRouteResearch();long rev=request.revision();
   var a=new RouteWorkflow.Outcome(rev,RouteWorkflow.Status.ROUTE_CANDIDATES,List.of(ida),"Hipótese recuperada; revalidar fontes e tarifas.");
   var b=back==null?new RouteWorkflow.Outcome(rev,RouteWorkflow.Status.ROUTE_PENDING,List.of(),"Retorno não selecionado"):new RouteWorkflow.Outcome(rev,RouteWorkflow.Status.ROUTE_CANDIDATES,List.of(back),"Hipótese recuperada; revalidar fontes e tarifas.");
   if(!i.acceptRoundTrip(request,new RouteWorkflow.RoundTrip(a,b)))return false;i.chooseRouteHypothesis(0);if(back!=null)i.chooseReturnHypothesis(0);return true;
  }catch(IOException|RuntimeException e){return false;}
 }
}
