package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
import java.net.URI;
/** Reviewed evidence contract; URL alone is not proof, acquisition and review are separate. */
public final class Pesquisador {
 private Pesquisador(){}
 public enum Authority { REGULATOR, CONCESSIONAIRE }
 public enum Status { VALIDATED, PENDING, CONFLICT }
 public record Evidence(String plazaId,String concession,String category,Cartografo.Direction direction,LocalDate from,LocalDate untilExclusive,long cents,Authority authority,String url,String document,boolean reviewed,boolean proportional,String scope){
  public Evidence(String plazaId,String concession,String category,Cartografo.Direction direction,LocalDate from,LocalDate untilExclusive,long cents,Authority authority,String url,String document,boolean reviewed,boolean proportional){this(plazaId,concession,category,direction,from,untilExclusive,cents,authority,url,document,reviewed,proportional,"");}

  public Evidence{Objects.requireNonNull(scope);for(String s:List.of(plazaId,concession,category,url,document))if(s.isBlank())throw new IllegalArgumentException("Evidência incompleta");Objects.requireNonNull(direction);Objects.requireNonNull(from);Objects.requireNonNull(untilExclusive);Objects.requireNonNull(authority);if(!untilExclusive.isAfter(from)||cents<0||!"https".equals(URI.create(url).getScheme()))throw new IllegalArgumentException("Tarifa inválida");}
 }
 public record Decision(Status status,Long cents,List<Evidence> evidence,String reason){public Decision{evidence=List.copyOf(evidence);}}
 public static Decision validate(Cartografo.Crossing crossing,String category,LocalDate date,List<Evidence> records){
  return validate(crossing,category,date,records,"");
 }
 public static Decision validate(Cartografo.Crossing crossing,String category,LocalDate date,List<Evidence> records,String confirmedScope){
  Objects.requireNonNull(confirmedScope);
  var applicable=records.stream().filter(e->e.reviewed()&&e.plazaId().equals(crossing.plaza().id())&&e.concession().equals(crossing.plaza().concession())&&e.category().equals(category)&&e.direction()==crossing.direction()&&!date.isBefore(e.from())&&date.isBefore(e.untilExclusive())).collect(java.util.stream.Collectors.toList());
  if(applicable.isEmpty())return new Decision(Status.PENDING,null,List.of(),"Sem evidência revisada vigente");
  // Free-flow may be proportional: a general rate alone cannot authorize it.
  if(crossing.plaza().kind()==Cartografo.Kind.FREE_FLOW||applicable.stream().anyMatch(Evidence::proportional)){
   if(confirmedScope.isBlank())return new Decision(Status.PENDING,null,applicable,"Validação específica de trecho/horário pendente");
   applicable=applicable.stream().filter(e->e.scope().equals(confirmedScope)).collect(java.util.stream.Collectors.toList());
   if(applicable.isEmpty())return new Decision(Status.PENDING,null,List.of(),"Sem tarifa vigente para o trecho confirmado");
  }else if(applicable.stream().anyMatch(e->!e.scope().isBlank()))return new Decision(Status.PENDING,null,applicable,"Escopo de tarifa não comprovado");
  if(applicable.stream().map(Evidence::cents).distinct().count()!=1)return new Decision(Status.CONFLICT,null,applicable,"Fontes divergentes");
  boolean regulator=applicable.stream().anyMatch(e->e.authority()==Authority.REGULATOR);
  boolean operator=applicable.stream().anyMatch(e->e.authority()==Authority.CONCESSIONAIRE);
  if(!regulator||!operator||applicable.stream().map(Evidence::url).distinct().count()<2)return new Decision(Status.PENDING,null,applicable,"Falta conferência cruzada ANTT/concessionária");
  return new Decision(Status.VALIDATED,applicable.get(0).cents(),applicable,"Tarifa integral conferida");
 }
 public static long total(List<Decision> decisions,boolean routeComplete){
  if(!routeComplete)throw new IllegalStateException("Cobertura da rota não comprovada");
  long total=0;for(var d:decisions){if(d.status()!=Status.VALIDATED||d.cents()==null)throw new IllegalStateException("Tarifa pendente");total=Math.addExact(total,d.cents());}return total;
 }
}
