package br.com.pontopedagio.core;
import java.net.URI;
import java.util.*;
/** Real network smoke test; no driver data, no fake evidence. Independent from deterministic regressions. */
public class LiveResearchProbe {
 public static void main(String[] args)throws Exception{
  boolean ok=true;
  try{
   var data=NationalPlazaCatalog.fetch();if(data.plazas().isEmpty())throw new IllegalStateException("Catálogo vazio");
   System.out.println("ANTT LIVE: "+data.plazas().size()+" praças; "+data.rejected()+" linhas rejeitadas");
   var concession=data.plazas().stream().filter(p->p.status()==NationalPlazaCatalog.Status.ACTIVE).map(NationalPlazaCatalog.Plaza::concession).findFirst().orElseThrow();
   var links=StatementInvestigation.discoverConcessions(List.of(concession),StatementInvestigation.PUBLIC,null);
   System.out.println("PESQUISADOR LIVE: "+links.stream().map(d->d.status()+" "+d.sources().size()+" fontes").toList());
   var tariff=TariffInvestigation.investigate(new StatementInvestigation.Result(List.of(),links),SourceDiscovery::fetchTariff);
   System.out.println("Tabelas candidatas: "+tariff.size()+"; valores candidatos: "+tariff.stream().mapToInt(t->t.candidates().size()).sum()+"; tarifas validadas: 0");
   if(links.stream().noneMatch(d->d.status()==StatementInvestigation.Status.DISCOVERED)||tariff.stream().allMatch(t->t.candidates().isEmpty()))ok=false;
  }catch(Exception e){System.out.println("ANTT LIVE: indisponível ou formato incompatível ("+e.getClass().getSimpleName()+": "+e.getMessage()+")");ok=false;}
  try{
   var e=PonteEvidencePilot.verify(PonteEvidencePilot.https(PonteEvidencePilot.REGULATOR),PonteEvidencePilot.https(PonteEvidencePilot.GEOGRAPHY),PonteEvidencePilot.https(PonteEvidencePilot.OPERATOR),PonteEvidencePilot.https(PonteEvidencePilot.HISTORY));
   System.out.println("PONTE LIVE: "+e.size()+" evidências tarifárias; "+(e.isEmpty()?"não validadas":e.get(0).cents()+" centavos, janela revisada 03/12/2026"));
   if(e.size()!=2)ok=false;
  }catch(Exception e){System.out.println("PONTE LIVE: "+e.getClass().getSimpleName()+": "+e.getMessage());ok=false;}
  String router=System.getenv("PONTO_ROUTER_URL"),geo=System.getenv("PONTO_GEOCODER_URL");
  if(router==null||router.isBlank()||geo==null||geo.isBlank())System.out.println("MAPAS LIVE: não configurado; sem consulta a demo público");
  else try{
   // Public civic references, not driver data. Route result is never evidence of an actual trip.
   var a=new GeocodingClient.Query("Praça da Sé","São Paulo","SP");
   var resolved=GeocodingClient.searchReference(URI.create(geo),a,RoutingClient::https);
   System.out.println("GEOCODER LIVE: "+resolved.status());
   var r=RoutingClient.alternatives(URI.create(router),new GeoRouteMatcher.Coordinate(-23.5505,-46.6333),new GeoRouteMatcher.Coordinate(-23.5614,-46.6560),RoutingClient::https);
   System.out.println("CARTÓGRAFO LIVE: "+r.status()+"; alternativas: "+r.routes().size());
   if(r.status()!=RoutingClient.Status.CANDIDATES||resolved.status()!=AddressResolver.Status.UNIQUE)ok=false;
  }catch(Exception e){System.out.println("MAPAS LIVE: falha "+e.getClass().getSimpleName());ok=false;}
  if(!ok)throw new IllegalStateException("Pesquisa externa não homologada");
 }
}
