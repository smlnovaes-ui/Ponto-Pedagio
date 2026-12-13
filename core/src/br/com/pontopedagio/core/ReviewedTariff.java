package br.com.pontopedagio.core;
import java.time.*;
import java.net.URI;
import java.util.*;
/** Explicit review boundary. No automatic promotion of a candidate, no guessed end date. */
public final class ReviewedTariff {
 private ReviewedTariff(){}
 public record Scope(Cartografo.Crossing crossing,int officialNumber,String category,LocalDate from,LocalDate untilExclusive,String concessionProof,String plazaProof,String intervalProof){
  public Scope{Objects.requireNonNull(crossing);Objects.requireNonNull(from);Objects.requireNonNull(untilExclusive);if(officialNumber<=0||!untilExclusive.isAfter(from)||List.of(category,concessionProof,plazaProof,intervalProof).stream().anyMatch(String::isBlank))throw new IllegalArgumentException("Escopo não comprovado");}
 }
 public record Operator(URI source,long cents,Scope scope,String document,boolean reviewed){
  public Operator{Objects.requireNonNull(source);Objects.requireNonNull(scope);if(cents<0||document.isBlank()||!"https".equals(source.getScheme())||source.getHost()==null||source.getUserInfo()!=null)throw new IllegalArgumentException("Fonte inválida");}
 }
 public static List<Pesquisador.Evidence> bind(RegulatoryActReader.Result act,Scope scope,Operator operator,boolean reviewed){
  if(!reviewed||!operator.reviewed()||!scope.equals(operator.scope())||act.status()!=RegulatoryActReader.Status.CANDIDATE||!scope.from().equals(act.effective())||!scope.category().equals("Passeio (2 eixos)")||scope.crossing().plaza().kind()!=Cartografo.Kind.CABINE)return List.of();
  if(!"www.gov.br".equalsIgnoreCase(act.source().getHost())||!act.source().getPath().startsWith(URI.create(SourceDiscovery.DIRECTORY).getPath()+"/")||act.source().getHost().equalsIgnoreCase(operator.source().getHost())||operator.source().getHost().endsWith(".gov.br"))return List.of();
  var rows=act.rows().stream().filter(r->r.plazaNumber()==scope.officialNumber()).collect(java.util.stream.Collectors.toList());if(rows.size()!=1)return List.of();
  var c=scope.crossing();var p=c.plaza();
  return List.of(new Pesquisador.Evidence(p.id(),p.concession(),scope.category(),c.direction(),scope.from(),scope.untilExclusive(),rows.get(0).cents(),Pesquisador.Authority.REGULATOR,act.source().toString(),"SHA-256 "+act.hash()+"; "+scope.plazaProof()+"; "+scope.intervalProof(),true,false),
   new Pesquisador.Evidence(p.id(),p.concession(),scope.category(),c.direction(),scope.from(),scope.untilExclusive(),operator.cents(),Pesquisador.Authority.CONCESSIONAIRE,operator.source().toString(),operator.document(),true,false));
 }
}
