package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.*;

/** Compare like-for-like evidence. A regulator's operative act outranks an operator notice. */
public final class TariffReconciliation {
 private TariffReconciliation(){}
 public enum Rule { PASSAGE, SECTION, TIME_WINDOW }
 public enum Authority { REGULATOR, OPERATOR }
 public enum Status { CONFIRMED, RESOLVED, PENDING, SUSPENDED }
 public record Scope(String uf,String concession,String road,int km,int category,Rule rule,String direction,String entry,String exit){
  public Scope{
   Objects.requireNonNull(rule);
   uf=clean(uf);concession=clean(concession);road=clean(road);direction=clean(direction);entry=clean(entry);exit=clean(exit);
   if(uf.isBlank()||concession.isBlank()||road.isBlank()||km<0||category<1||direction.isBlank()||
      rule==Rule.SECTION&&(entry.isBlank()||exit.isBlank())||rule==Rule.TIME_WINDOW&&(entry.isBlank()||exit.isBlank()))
    throw new IllegalArgumentException("Escopo incompleto");
  }
  private static String clean(String s){return s==null?"":NationalPlazaCatalog.norm(s);}
 }
 public record Evidence(Scope scope,Authority authority,BigDecimal full,LocalDate from,LocalDate through,
                        URI source,boolean verified,boolean suspended){
  public Evidence{
   Objects.requireNonNull(scope);Objects.requireNonNull(authority);Objects.requireNonNull(from);Objects.requireNonNull(source);
   if(full==null||full.signum()<0||full.scale()>2||through!=null&&through.isBefore(from))
    throw new IllegalArgumentException("Tarifa inválida");
  }
  boolean covers(LocalDate day){return !day.isBefore(from)&&(through==null||!day.isAfter(through));}
 }
 public record Decision(Status status,BigDecimal full,List<URI> sources){
  public Decision{sources=List.copyOf(sources);}
 }
 /** Inputs marked verified must come from a validated official reader, never from OCR alone. */
 public static Decision resolve(Scope scope,LocalDate day,Collection<Evidence> input){
  Objects.requireNonNull(scope);Objects.requireNonNull(day);
  var applicable=input.stream().filter(e->e.scope().equals(scope)&&e.covers(day)&&e.verified()).toList();
  var regulators=applicable.stream().filter(e->e.authority()==Authority.REGULATOR).toList();
  var sources=applicable.stream().map(Evidence::source).distinct().toList();
  if(regulators.stream().anyMatch(Evidence::suspended))return new Decision(Status.SUSPENDED,null,sources);
  if(regulators.isEmpty())return new Decision(Status.PENDING,null,sources);
  var prices=new TreeSet<BigDecimal>();regulators.forEach(e->prices.add(e.full()));
  if(prices.size()!=1)return new Decision(Status.PENDING,null,sources);
  var price=prices.first();
  boolean differs=applicable.stream().anyMatch(e->e.authority()==Authority.OPERATOR&&
   (e.suspended()||e.full().compareTo(price)!=0));
  return new Decision(differs?Status.RESOLVED:Status.CONFIRMED,price,sources);
 }
 /** Existing official physical-plaza readers have already checked identity and act scope. */
 static boolean mayReplaceOperator(NationalTollCatalog.Toll toll,LocalDate from,BigDecimal price,URI official){
  if(toll.sourceKind()!=NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR||from==null||!from.equals(toll.validFrom())||
     toll.carTariff()==null||!ArtespPublicationReader.allowed(official)&&!StateTariffReader.allowed(official))return false;
  try{
   var scope=new Scope(toll.uf(),toll.concession(),toll.road(),toll.kmMeters(),1,Rule.PASSAGE,toll.direction(),"","");
   var operator=URI.create(toll.sourceUrl());
   if(!TariffSourceMonitor.allowed(operator))return false;
   var decision=resolve(scope,from,List.of(
    new Evidence(scope,Authority.REGULATOR,price,from,null,official,true,false),
    new Evidence(scope,Authority.OPERATOR,toll.carTariff(),from,toll.validTo(),operator,true,false)));
   return decision.status()==Status.RESOLVED||decision.status()==Status.CONFIRMED;
  }catch(RuntimeException ex){return false;}
 }
}
