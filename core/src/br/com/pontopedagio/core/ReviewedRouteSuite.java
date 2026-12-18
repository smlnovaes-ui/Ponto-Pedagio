package br.com.pontopedagio.core;

import java.io.*;
import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/** Independently reviewed reference legs. Empty until evidence is supplied and reviewed. */
public final class ReviewedRouteSuite {
 private ReviewedRouteSuite(){}
 public static final String HEADER="id\torigem\tdestino\tdata\tsha256_geometria\tids_ordenados\ttotal\tpronto\tevidencia\tprodutor\trevisor";
 public record Reference(String id,String origin,String destination,LocalDate day,String geometryHash,
                         RouteEvaluation.Expected expected,URI evidence,String producer,String reviewer){}
 private static boolean evidence(URI u){
  if(u==null||!"https".equals(u.getScheme())||u.getUserInfo()!=null||u.getPort()!=-1||u.getFragment()!=null)return false;
  return TariffSourceMonitor.allowed(u)||"github.com".equals(u.getHost())&&u.getQuery()==null&&
   u.getPath().matches("/smlnovaes-ui/Ponto-Pedagio/blob/[a-f0-9]{40}/[A-Za-z0-9_./-]+")&&!u.getPath().contains("..");
 }
 public static List<Reference> parse(String tsv){
  if(tsv==null||tsv.length()>500000)throw new IllegalArgumentException("Referências inválidas");
  var lines=tsv.split("\\R");if(lines.length==0||!lines[0].equals(HEADER))throw new IllegalArgumentException("Cabeçalho inválido");
  var rows=new ArrayList<Reference>();var ids=new HashSet<String>();
  for(int i=1;i<lines.length;i++)if(!lines[i].isBlank()){
   var f=lines[i].split("\\t",-1);
   if(f.length!=11||f[0].isBlank()||!ids.add(f[0])||f[1].isBlank()||f[2].isBlank()||
      !f[4].matches("[a-f0-9]{64}")||!Set.of("true","false").contains(f[7])||
      f[9].isBlank()||f[10].isBlank()||f[9].equalsIgnoreCase(f[10]))
    throw new IllegalArgumentException("Referência inválida na linha "+(i+1));
   URI source=URI.create(f[8]);if(!evidence(source))throw new IllegalArgumentException("Evidência inválida");
   var points=f[5].isEmpty()?List.<String>of():List.of(f[5].split(",",-1));
   if(new HashSet<>(points).size()!=points.size()||points.stream().anyMatch(String::isBlank))throw new IllegalArgumentException("IDs inválidos");
   var total=new BigDecimal(f[6]);if(total.signum()<0||total.scale()>2)throw new IllegalArgumentException("Total inválido");
   rows.add(new Reference(f[0],f[1],f[2],LocalDate.parse(f[3]),f[4],
    new RouteEvaluation.Expected(points,total,Boolean.parseBoolean(f[7])),source,f[9],f[10]));
  }return List.copyOf(rows);
 }
 public static RouteEvaluation.Report run(List<Reference> refs,LocalRouteCache.Reader reader,NationalTollCatalog.Catalog catalog){
  var checks=new ArrayList<RouteEvaluation.Check>();
  for(var r:refs)try{
   String path=LocalRouteCache.legFile(reader.read("route-cache/index.tsv"),r.origin(),r.destination()).orElseThrow();
   String hash=TariffSourceMonitor.digest(reader.read(path).getBytes(StandardCharsets.UTF_8));
   if(!hash.equals(r.geometryHash())){checks.add(new RouteEvaluation.Check(r.id(),false,"Geometria mudou"));continue;}
   var trip=LocalRouteCache.roundTrip(r.origin(),r.destination(),reader).orElseThrow();
   var geometry=trip.outbound().alternatives().get(0);
   checks.add(RouteEvaluation.compare(r.id(),geometry,catalog,r.day(),r.expected()));
  }catch(Exception e){checks.add(new RouteEvaluation.Check(r.id(),false,"Referência ou rota indisponível"));}
  return new RouteEvaluation.Report(checks);
 }
}
