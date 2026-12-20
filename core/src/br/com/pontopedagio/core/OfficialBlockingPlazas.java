package br.com.pontopedagio.core;

import java.util.*;

/** P05 is the BR-465 access blockade for the same Viúva Graça charging section as P04. */
public final class OfficialBlockingPlazas {
 private OfficialBlockingPlazas(){}
 public static final String SOURCE="https://portal.antt.gov.br/documents/498202/0/Voto%2BDGS%2B019-2023.pdf/5d9039d6-bdf5-877c-cea6-3bb4f34e8aa3?t=1677598730613";
 public static final String ACCESS_SOURCE="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/br-116-101-sp-rj/arquivos-para-download/esclarecimentos/ata-de-respostas-aos-pedidos-de-esclarecimentos_-edital-no-03-2021.pdf";
 private static boolean identity(NationalTollCatalog.Toll t,String name,int km){
  return t.road().equals("BR-116")&&t.uf().equals("RJ")&&t.kmMeters()==km&&
   NationalPlazaCatalog.norm(t.concession()).equals("ecovias_rio_minas")&&NationalPlazaCatalog.norm(t.name()).equals(name);
 }
 public static boolean blocking(NationalTollCatalog.Toll t){return identity(t,"p05_viúva_graça_b",213103)||identity(t,"p05_viuva_graca_b",213103);}
 public static boolean main(NationalTollCatalog.Toll t){return identity(t,"p04_viúva_graça",211674)||identity(t,"p04_viuva_graca",211674);}
 public record Review(Set<String> excluded,Set<String> pending,List<String> notes,List<String> blockers){
  public Review{excluded=Set.copyOf(excluded);pending=Set.copyOf(pending);notes=List.copyOf(notes);blockers=List.copyOf(blockers);}
  public static Review empty(){return new Review(Set.of(),Set.of(),List.of(),List.of());}
 }
 public static Review review(OpenRouting.Geometry geometry,List<TollRouteSimulator.Passage> candidates){
  var excluded=new HashSet<String>();var pending=new HashSet<String>();var notes=new ArrayList<String>();var blockers=new ArrayList<String>();
  var mains=candidates.stream().filter(p->main(p.toll())&&TollRouteSimulator.hasLocalRoadEvidence(geometry,p)).toList();
  for(var p:candidates){
   var t=p.toll();if(!blocking(t))continue;
   boolean access=TollRouteSimulator.hasRoadEvidence(geometry,t,"BR-465");
   boolean mainNearby=mains.stream().anyMatch(m->Math.abs(m.distanceAlong()-p.distanceAlong())<=5000d);
   if(mainNearby&&!access){
    excluded.add(t.id());notes.add("P05 Viúva Graça (B) fora do subtotal. A rota passa pela P04 na pista principal, sem passagem confirmada na cabine de acesso à BR-465.");
   }else if(!access||!mains.isEmpty()){
    pending.add(t.id());blockers.add("Viúva Graça (B): confirmar a passagem pela cabine de acesso e sua relação com a praça principal.");
   }
  }
  return new Review(excluded,pending,notes,blockers);
 }
}
