package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;

/** Applies independently corroborated fixed tolls to a temporary route catalog.
 * Passage and direction are checked by the same simulator used for totals.
 */
public final class ResearchTariffIntegration {
 private ResearchTariffIntegration(){}
 public record Result(NationalTollCatalog.Catalog catalog,Set<String> applied) {
  public Result { applied=Set.copyOf(applied); }
 }
 private static String norm(String s){return NationalPlazaCatalog.norm(s==null?"":s).replace('_',' ').strip();}
 private static boolean regulator(URI u,String name){
  if(!JurisdictionDiscovery.official(u))return false;
  String host=u.getHost().toLowerCase(Locale.ROOT),path=u.getPath().toLowerCase(Locale.ROOT),r=norm(name);
  if(r.equals("antt"))return host.equals("anttlegis.antt.gov.br")||host.equals("dados.antt.gov.br")||
   host.equals("www.gov.br")&&path.startsWith("/antt/");
  if(r.equals("artesp"))return host.equals("artesp.sp.gov.br")||host.equals("www.artesp.sp.gov.br")||
   host.equals("dadosabertos.artesp.sp.gov.br");
  if(r.equals("agetransp"))return host.equals("agetransp.rj.gov.br")||host.equals("www.agetransp.rj.gov.br");
  if(r.equals("artemig"))return host.equals("artemig.mg.gov.br");
  return false;
 }
 private static boolean token(String text,String token){
  return !token.isBlank()&&(" "+norm(text)+" ").contains(" "+norm(token)+" ");
 }
 private static boolean matchesDirection(String excerpt,Cartografo.Direction direction){
  boolean up=token(excerpt,"crescente"),down=token(excerpt,"decrescente");
  boolean both=token(excerpt,"ambos os sentidos")||token(excerpt,"dois sentidos")||up&&down;
  return both||direction!=null&&(direction==Cartografo.Direction.CRESCENTE?up:down);
 }
 private static boolean catalogDirection(String raw,Cartografo.Direction direction){
  String n=norm(raw);
  boolean up=token(n,"crescente"),down=token(n,"decrescente");
  if(token(n,"ambos")||token(n,"dois sentidos")||up&&down)return true;
  return direction!=null&&(direction==Cartografo.Direction.CRESCENTE?up:down);
 }
 /** Only fixed physical plazas can be updated from a price row. Free Flow keeps its rule engine. */
 public static Result apply(OpenRouting.Geometry geometry,NationalTollCatalog.Catalog catalog,LocalDate day,
                            Map<String,AdaptiveTollResearch.Result> researched){
  var sim=TollRouteSimulator.simulate(geometry,catalog,day);
  var plazas=NationalTollCatalog.toPlazaCatalog(catalog);
  var passages=new HashMap<String,TollRouteSimulator.Passage>();
  for(var p:sim.physical())if(TollRouteSimulator.hasLocalRoadEvidence(geometry,p))passages.put(p.toll().id(),p);
  var updates=new HashMap<String,NationalTollCatalog.Toll>();
  for(var t:catalog.tolls()){
   var result=researched.get(t.id());if(result==null||result.status()!=AdaptiveTollResearch.Status.CORROBORATED||
      !passages.containsKey(t.id())||TollSemantics.kind(t)!=TollSemantics.Kind.PHYSICAL||
      !TollSemantics.confirmedActive(t)||t.concession().isBlank()||t.regulator().isBlank())continue;
   // A hold or a later revision must never be bypassed by a search result.
   var current=t.at(day);
   if(!t.holds().isEmpty()||!t.revisions().isEmpty()||t.carExempt())continue;
   var plaza=plazas.plazas().stream().filter(p->p.name().equals(t.name())&&p.road().equals(t.road())&&
     p.uf().equals(t.uf())&&p.kmMeters()==t.kmMeters()&&p.concession().equals(t.concession())).findFirst();
   if(plaza.isEmpty())continue;
   var direction=RouteCorridor.inferDirectionFromCatalog(geometry,plaza.get(),plazas).orElse(null);
   if(!catalogDirection(t.direction(),direction))continue;
   var accepted=new ArrayList<AdaptiveTollResearch.Finding>();
   for(var f:result.findings()){
    if(f.price()==null||f.price().signum()<0||f.price().scale()>2||f.from()==null||
       day.isBefore(f.from())||f.through()!=null&&day.isAfter(f.through())||
       !token(f.excerpt(),t.uf())||!matchesDirection(f.excerpt(),direction))continue;
    // Re-extract the exact identity from the evidence row as a second check.
    if(AdaptiveTollResearch.extract(t,day,f.source(),f.linkedFrom(),
       "Vigente a partir de "+f.from().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu"))+
       "\n"+f.excerpt()).stream().noneMatch(x->x.price().compareTo(f.price())==0))continue;
    boolean gov=f.linkedFrom()==null&&regulator(f.source(),t.regulator());
    boolean op=f.linkedFrom()!=null&&regulator(f.linkedFrom(),t.regulator())&&
      JurisdictionDiscovery.publicHttps(f.source())&&!JurisdictionDiscovery.official(f.source())&&
      !f.source().getHost().equalsIgnoreCase(f.linkedFrom().getHost());
    if(gov||op)accepted.add(f);
   }
   var government=accepted.stream().filter(f->f.linkedFrom()==null).toList();
   var operators=accepted.stream().filter(f->f.linkedFrom()!=null).toList();
   boolean linked=operators.stream().anyMatch(o->government.stream().anyMatch(g->g.source().equals(o.linkedFrom())));
   if(!linked||accepted.stream().map(f->f.price().stripTrailingZeros()).distinct().count()!=1)continue;
   var chosen=government.stream().max(Comparator.comparing(AdaptiveTollResearch.Finding::from)).orElseThrow();
   LocalDate from=accepted.stream().map(AdaptiveTollResearch.Finding::from).max(LocalDate::compareTo).orElseThrow();
   LocalDate through=accepted.stream().map(AdaptiveTollResearch.Finding::through).filter(Objects::nonNull)
      .min(LocalDate::compareTo).orElse(null);
   if(current.validFrom()!=null&&(from.isBefore(current.validFrom())||
      from.equals(current.validFrom())&&current.carTariff()!=null&&current.carTariff().compareTo(chosen.price())!=0))continue;
   String sources=chosen.source()+" | "+operators.get(0).source();
   updates.put(t.id(),new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),
    t.kmMeters(),t.latitude(),t.longitude(),t.regulator(),t.direction(),t.type(),t.status(),
    Map.of("categoria_1",chosen.price()),from,through,
    t.regulator().equalsIgnoreCase("ANTT")?NationalTollCatalog.SourceKind.OFFICIAL_ANTT:NationalTollCatalog.SourceKind.OFFICIAL_STATE,
    sources,Instant.now()));
  }
  var rows=catalog.tolls().stream().map(t->updates.getOrDefault(t.id(),t)).toList();
  return new Result(new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs()),updates.keySet());
 }
}
