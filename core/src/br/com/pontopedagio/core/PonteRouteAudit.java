package br.com.pontopedagio.core;
import java.util.*;
/** Narrow QA corridor: ordered official bridge reference and toll plaza, not a universal road matcher. */
public final class PonteRouteAudit {
 private PonteRouteAudit(){}
 public static final GeoRouteMatcher.Coordinate RIO=new GeoRouteMatcher.Coordinate(-22.903,-43.174);
 public static final GeoRouteMatcher.Coordinate NITEROI=new GeoRouteMatcher.Coordinate(-22.885,-43.105);
 // ANTT cadastral bridge reference (monitoring report) and official plaza coordinate.
 private static final GeoRouteMatcher.Coordinate BRIDGE=new GeoRouteMatcher.Coordinate(-22.872761019155,-43.134134227459);
 private static final GeoRouteMatcher.Coordinate TOLL=new GeoRouteMatcher.Coordinate(-22.877944,-43.115734);
 private record Projection(double along,double offset){}
 private static Optional<Projection> locate(OpenRouting.Geometry geometry,GeoRouteMatcher.Coordinate p){
  double along=0;var hits=new ArrayList<Projection>();var pts=geometry.points();
  for(int k=1;k<pts.size();k++){
   var a=pts.get(k-1);var b=pts.get(k);double dx=GeoRouteMatcher.x(a,b),dy=GeoRouteMatcher.y(a,b),len=Math.hypot(dx,dy);
   if(len==0)continue;
   if(len>1500)return Optional.empty();
   double px=GeoRouteMatcher.x(a,p),py=GeoRouteMatcher.y(a,p);
   double t=Math.max(0,Math.min(1,(px*dx+py*dy)/(len*len)));
   double offset=Math.hypot(px-t*dx,py-t*dy);
   if(offset<=150)hits.add(new Projection(along+t*len,offset));along+=len;
  }
  var best=hits.stream().min(Comparator.comparingDouble(Projection::offset));
  if(best.isEmpty()||hits.stream().anyMatch(h->Math.abs(h.along-best.get().along)>400))return Optional.empty();
  return best;
 }
 public static boolean passes(OpenRouting.Geometry g){
  if(g.distanceMeters()<8000||g.distanceMeters()>50000)return false;
  var a=locate(g,BRIDGE);var b=locate(g,TOLL);
  return a.isPresent()&&b.isPresent()&&b.get().along>a.get().along+500;
 }
 public static Optional<PonteEvidencePilot.Proposal> research(Intake i,LocalRoutingBridge.Engine engine,PonteEvidencePilot.Transport transport)throws java.io.IOException{
  if(!PonteEvidencePilot.supports(i))return Optional.empty();
  long rev=i.revision();
  var route=LocalRoutingBridge.search(RIO,NITEROI,engine);
  // Require every offered alternative to pass the same narrow corridor; ambiguous alternatives block.
  if(route.status()!=RoutingClient.Status.CANDIDATES||route.routes().isEmpty()||!route.routes().stream().allMatch(PonteRouteAudit::passes)||i.revision()!=rev)return Optional.empty();
  return PonteEvidencePilot.research(i,transport);
 }
}
