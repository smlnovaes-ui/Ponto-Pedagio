package br.com.pontopedagio.core;
import java.util.*;
import java.util.regex.*;
import java.math.BigDecimal;
import java.time.*;

/** Detailed statement first. A named transaction produces candidates, never a geographic certification. */
public final class StatementGeography {
 private StatementGeography(){}
 public enum Status { CANDIDATE, AMBIGUOUS, GENERIC, NOT_FOUND, CONFLICT }
 public record Hints(Set<String> roads,Set<String> states,Set<Integer> meters){public Hints{roads=Set.copyOf(roads);states=Set.copyOf(states);meters=Set.copyOf(meters);}}
 public record Result(String transactionId,Status status,List<NationalPlazaCatalog.Plaza> candidates,String reason){public Result{candidates=List.copyOf(candidates);}}
 static final Pattern ROAD=Pattern.compile("(?i)\\b([A-Z]{2,3})\\s*-\\s*([0-9]{1,3})\\b");
 static final Pattern UF=Pattern.compile("(?i)(?:/|\\bUF\\s*[:=]?\\s*)(AC|AL|AP|AM|BA|CE|DF|ES|GO|MA|MT|MS|MG|PA|PB|PR|PE|PI|RJ|RN|RS|RO|RR|SC|SP|SE|TO)\\b");
 static final Pattern KM=Pattern.compile("(?i)\\bKM\\s*[:=]?\\s*([0-9]{1,4})(?:([+,\\.])([0-9]{1,3}))?\\b");
 public static Hints hints(String text){
  Set<String> roads=new HashSet<>(),states=new HashSet<>();Set<Integer> meters=new HashSet<>();
  var r=ROAD.matcher(text);while(r.find())roads.add(NationalPlazaCatalog.normalizeRoad(r.group(1)+"-"+r.group(2)));
  var u=UF.matcher(text);while(u.find())states.add(u.group(1).toUpperCase(Locale.ROOT));
  var k=KM.matcher(text);while(k.find()){
   int m=Integer.parseInt(k.group(1))*1000;if(k.group(3)!=null){String fraction=k.group(3);m+=k.group(2).equals("+")?Integer.parseInt(fraction):new BigDecimal("0."+fraction).movePointRight(3).intValueExact();}
   meters.add(m);
  }return new Hints(roads,states,meters);
 }
 static String normalize(String s){return NationalPlazaCatalog.norm(s).replace('_',' ');}
 static boolean phrase(String text,String name){String key=normalize(name);return key.length()>=4&&(" "+normalize(text)+" ").contains(" "+key+" ");}
 static String plazaName(String name){return name.replaceFirst("(?i)^P\\s*0*[0-9]+\\s*[-–:]?\\s*","").strip();}
 /** Source labels can be abbreviated; don't match short identifiers alone. */
 static boolean nameMatches(String desc,NationalPlazaCatalog.Plaza p){return phrase(desc,plazaName(p.name()));}
 static Set<String> explicitValues(String text,String label){
  var m=Pattern.compile("(?:^|[;|])\\s*"+label+"\\s*[:=]\\s*([^;|]+)").matcher(java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT));
  var values=new LinkedHashSet<String>();while(m.find())values.add(normalize(m.group(1)));return values;
 }
 static String explicit(String text,String label){return explicitValues(text,label).stream().findFirst().orElse("");}
 static boolean conflictingLabels(String text){return List.of("municipio","concessionaria","sentido","praca(?: de pedagio)?").stream().anyMatch(k->explicitValues(text,k).size()>1);}
 public static Result match(Extractor.Transaction t,NationalPlazaCatalog.Catalog catalog){
  String d=t.description();var h=hints(d);
  if(conflictingLabels(d)||h.roads().size()>1||h.states().size()>1||h.meters().size()>1)return new Result(t.id(),Status.CONFLICT,List.of(),"Descrição contém identificadores conflitantes");
  if(t.kind()==Extractor.Kind.NON_TOLL||t.debitCents()<0)return new Result(t.id(),Status.NOT_FOUND,List.of(),"Lançamento não elegível");
  var named=catalog.plazas().stream().filter(p->nameMatches(d,p)).collect(java.util.stream.Collectors.toList());
  var filtered=catalog.plazas().stream().filter(p->(h.roads().isEmpty()||h.roads().contains(p.road()))&&(h.states().isEmpty()||h.states().contains(p.uf()))&&(h.meters().isEmpty()||h.meters().contains(p.kmMeters()))).collect(java.util.stream.Collectors.toList());
  // Without exact name, require road + kilometre + UF; price alone never identifies a plaza.
  boolean structured=!h.roads().isEmpty()&&!h.states().isEmpty()&&!h.meters().isEmpty();
  if(named.isEmpty()&&!structured)return new Result(t.id(),h.roads().isEmpty()&&h.states().isEmpty()&&h.meters().isEmpty()?Status.GENERIC:Status.NOT_FOUND,List.of(),"Sem identificação suficiente; investigar percurso");
  String municipality=explicit(d,"municipio"),concession=explicit(d,"concessionaria");
  String plaza=explicit(d,"praca(?: de pedagio)?");
  var candidates=filtered.stream().filter(p->plaza.isEmpty()||normalize(plazaName(p.name())).equals(plaza)).filter(p->named.isEmpty()||named.contains(p)).filter(p->GeographicKnowledge.compatible(municipality,p.municipality(),p.uf())).filter(p->concession.isEmpty()||normalize(p.concession()).equals(concession)).collect(java.util.stream.Collectors.toList());
  if(candidates.isEmpty())return new Result(t.id(),Status.CONFLICT,List.of(),"Nome e identificadores não coincidem com o catálogo");
  if(!named.isEmpty()&&!structured&&candidates.size()==1&&h.roads().isEmpty()&&h.states().isEmpty()&&municipality.isEmpty()&&concession.isEmpty())return new Result(t.id(),Status.AMBIGUOUS,candidates,"Nome isolado não identifica a praça");
  if(candidates.size()!=1)return new Result(t.id(),Status.AMBIGUOUS,candidates,"Mais de uma praça ou concessão compatível");
  var p=candidates.get(0);
  return new Result(t.id(),Status.CANDIDATE,candidates,p.status()==NationalPlazaCatalog.Status.INACTIVE?"Praça inativa na base atual; investigar operação histórica":"Identificação candidata; confirmar vigência da concessão e tarifa");
 }
}
