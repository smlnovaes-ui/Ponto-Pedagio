package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
import static br.com.pontopedagio.core.Cartografo.*;
import static br.com.pontopedagio.core.Pesquisador.*;
/** Reviewed public snapshot: not a live national route provider. No inferred distances. */
public final class DutraPilot {
 private DutraPilot(){}
 public static final String RIOSP_GEO="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ccr-rio-sp/localizacao-das-pracas-de-pedagio";
 public static final String RIO_MINAS_GEO="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ecoriominas/revisoes-e-reajustes/localizacao-das-pracas-de-pedagio";
 public static final String MOTIVA_TARIFF="https://rodovias.motiva.com.br/riosp/noticias/2026/agosto/pedagios-da-via-dutra-e-da-rio-santos-terao-novos-valores-a-part/";
 public static final Plaza ITATIAIA=new Plaza("riosp.P07","Itatiaia","BR-116","RJ","Itatiaia",317500,"RioSP",Kind.CABINE,Charge.BOTH,RIOSP_GEO);
 public static final Plaza VIUVA=new Plaza("riominas.P04","Viúva Graça","BR-116","RJ","Seropédica",211674,"Ecovias Rio Minas",Kind.CABINE,Charge.BOTH,RIO_MINAS_GEO);
 public static final Plaza VIUVA_B=new Plaza("riominas.P05","Viúva Graça (B)","BR-116","RJ","Seropédica",213103,"Ecovias Rio Minas",Kind.CABINE,Charge.BOTH,RIO_MINAS_GEO);
 public static final Plaza MOREIRA=new Plaza("riosp.P06","Moreira César","BR-116","SP","Pindamonhangaba",86900,"RioSP",Kind.CABINE,Charge.BOTH,RIOSP_GEO);
 public static List<Plaza> catalog(){return List.of(ITATIAIA,VIUVA,VIUVA_B,MOREIRA);}
 /** Valid only for the previously researched snapshot, not a promised next reajuste date. */
 public static List<Evidence> reviewedSnapshot(){
  var out=new ArrayList<Evidence>();var start=LocalDate.of(2026,9,1);var end=LocalDate.of(2026,12,13);
  for(var p:List.of(ITATIAIA,MOREIRA))for(var d:Direction.values()){
   long cents=p==ITATIAIA?1470:1710;
   out.add(new Evidence(p.id(),p.concession(),"Passeio (2 eixos)",d,start,end,cents,Authority.REGULATOR,OfficialSources.Source.ANTT_RIOSP.url,"Tabela ANTT consultada em 12/12/2026",true,false));
   out.add(new Evidence(p.id(),p.concession(),"Passeio (2 eixos)",d,start,end,cents,Authority.CONCESSIONAIRE,MOTIVA_TARIFF,"Vigência 01/09/2026, Deliberação 1053",true,false));
  }
  // ANTT's current row was found but the concessionaire cross-check is incomplete.
  for(var p:List.of(VIUVA,VIUVA_B))for(var d:Direction.values())
   out.add(new Evidence(p.id(),p.concession(),"Passeio (2 eixos)",d,LocalDate.of(2026,3,22),end,1720,Authority.REGULATOR,OfficialSources.Source.ANTT_RIOMINAS.url,"Tabela ANTT atualizada 23/03/2026; cabeçalho de vigência inconsistente",false,false));
  return List.copyOf(out);
 }
 /** Alternatives are hypotheses, never a claim that the driver crossed both variants. */
 public static List<SequentialAssociation.Route> routeHypotheses(){
  var routes=new ArrayList<SequentialAssociation.Route>();
  for(var a:List.of(VIUVA,VIUVA_B))for(var b:List.of(VIUVA,VIUVA_B)){
   routes.add(new SequentialAssociation.Route(a.id()+"/"+b.id(),List.of(
    new SequentialAssociation.Point(ITATIAIA,Direction.DECRESCENTE,null,null),
    new SequentialAssociation.Point(a,Direction.DECRESCENTE,null,null),
    new SequentialAssociation.Point(b,Direction.CRESCENTE,null,null),
    new SequentialAssociation.Point(ITATIAIA,Direction.CRESCENTE,null,null))));
  }
  return List.copyOf(routes);
 }
 public record Candidate(Extractor.Transaction transaction,List<Plaza> alternatives,Direction direction){public Candidate{alternatives=List.copyOf(alternatives);}}
 /** Only a corridor hypothesis, not a resolved route: P04/P05 distinction remains open. */
 public static List<Candidate> lavrinhasRioRoundTrip(List<Extractor.Transaction> selected){
  var rows=selected.stream().sorted(Comparator.comparing(Extractor.Transaction::time)).collect(java.util.stream.Collectors.toList());
  if(rows.size()!=4||!rows.get(0).time().toLocalDate().equals(rows.get(1).time().toLocalDate())||!rows.get(2).time().toLocalDate().equals(rows.get(3).time().toLocalDate())||!rows.get(2).time().toLocalDate().isAfter(rows.get(1).time().toLocalDate()))return List.of();
  return List.of(new Candidate(rows.get(0),List.of(ITATIAIA),Direction.DECRESCENTE),new Candidate(rows.get(1),List.of(VIUVA,VIUVA_B),Direction.DECRESCENTE),new Candidate(rows.get(2),List.of(VIUVA,VIUVA_B),Direction.CRESCENTE),new Candidate(rows.get(3),List.of(ITATIAIA),Direction.CRESCENTE));
 }
}
