package br.com.pontopedagio.core;

import java.net.URI;
import java.time.*;
import java.util.*;

/**
 * Shared, dated view of the eight foundations. Derived from the existing catalog and
 * reviewed evidence. Completeness here never certifies that a particular route was driven.
 */
public final class FundamentalBase {
 private FundamentalBase(){}
 public static final int SCHEMA_VERSION=1;
 public enum Dimension { GEOGRAPHY, ROAD, TARIFF, REGULATION, DOCUMENTS, CALCULATION, AUDIT, TESTS }
 public enum State { VERIFIED, INCOMPLETE, MISSING }
 public enum Rule { FIXED, TIME_WINDOW, SECTION, UNKNOWN, NON_CHARGE }
 public record Fact(State state,String detail,List<String> sources){
  public Fact{Objects.requireNonNull(state);Objects.requireNonNull(detail);sources=List.copyOf(sources);}
 }
 public record Row(String id,String uf,String road,int km,Rule rule,Map<Dimension,Fact> facts){
  public Row{facts=Map.copyOf(facts);if(facts.size()!=Dimension.values().length)throw new IllegalArgumentException("Base incompleta");}
  public boolean complete(){return facts.values().stream().allMatch(f->f.state()==State.VERIFIED);}
  public List<Dimension> gaps(){return Arrays.stream(Dimension.values()).filter(d->facts.get(d).state()!=State.VERIFIED).toList();}
 }
 public record Report(LocalDate day,List<Row> rows){
  public Report{rows=List.copyOf(rows);}
  public long count(String uf,Dimension dimension,State state){return rows.stream().filter(r->r.uf().equals(uf)&&r.facts().get(dimension).state()==state).count();}
  public long complete(String uf){return rows.stream().filter(r->r.uf().equals(uf)&&r.complete()).count();}
  public long total(String uf){return rows.stream().filter(r->r.uf().equals(uf)).count();}
 }
 private static Fact fact(State s,String detail,String... sources){
  return new Fact(s,detail,Arrays.stream(sources).filter(x->x!=null&&!x.isBlank()).distinct().toList());
 }
 private static boolean coordinate(String raw,boolean lat){
  try{double n=Double.parseDouble(raw.replace(',','.'));return Double.isFinite(n)&&Math.abs(n)<=(lat?90:180);}
  catch(RuntimeException e){return false;}
 }
 private static boolean sameCoordinate(String a,String b){
  try{return Math.abs(Double.parseDouble(a.replace(',','.'))-Double.parseDouble(b.replace(',','.')))<0.00001;}
  catch(RuntimeException e){return false;}
 }
 private static boolean source(String raw){
  try{return TariffSourceMonitor.allowed(URI.create(raw))||ArtespPublicationReader.allowed(URI.create(raw))||
    StateTariffReader.allowed(URI.create(raw))||AnttLegislation.allowed(URI.create(raw));}
  catch(RuntimeException e){return false;}
 }
 private static boolean official(NationalTollCatalog.Toll t){
  return Set.of(NationalTollCatalog.SourceKind.OFFICIAL_STATE,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,
   NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR).contains(t.sourceKind())&&source(t.sourceUrl())&&!t.retrievedAt().equals(Instant.EPOCH);
 }
 private static boolean responsibleAuthority(NationalTollCatalog.Toll t){
  if(!official(t))return false;
  URI u=safeUri(t.sourceUrl());if(u==null||u.getHost()==null)return false;
  String h=u.getHost().toLowerCase(Locale.ROOT),r=NationalPlazaCatalog.norm(t.regulator());
  if(t.sourceKind()==NationalTollCatalog.SourceKind.OFFICIAL_ANTT)
   return r.equals("antt")&&(h.equals("anttlegis.antt.gov.br")||
    h.equals("www.gov.br")&&u.getPath().startsWith("/antt/"));
  if(t.sourceKind()!=NationalTollCatalog.SourceKind.OFFICIAL_STATE)return false;
  return switch(t.uf()){
   case "SP" -> r.equals("artesp")&&(h.equals("doe.sp.gov.br")||h.equals("do-api-web-search.doe.sp.gov.br")||
     h.equals("www.artesp.sp.gov.br")||h.equals("artesp.sp.gov.br"));
   case "RJ" -> r.equals("agetransp")&&(h.equals("www.agetransp.rj.gov.br")||h.equals("agetransp.rj.gov.br"));
   case "MG" -> r.equals("artemig")&&h.equals("artemig.mg.gov.br");
   default -> false;
  };
 }
 private static boolean direction(String d){
  return Set.of("crescente","decrescente","ambos","both","dois sentidos","crescente e decrescente",
   "decrescente e crescente","crescente decrescente","decrescente crescente","norte","sul","leste","oeste",
   "norte e sul","leste e oeste","capital","litoral").contains(NationalPlazaCatalog.norm(d).replace('_',' '));
 }
 private static String locationSource(NationalTollCatalog.Toll t,OfficialArtespLocations artesp){
  if(!coordinate(t.latitude(),true)||!coordinate(t.longitude(),false))return "";
  if(artesp!=null){
   var a=artesp.find(t);
   if(a.isPresent()&&sameCoordinate(t.latitude(),a.get().lat())&&sameCoordinate(t.longitude(),a.get().lon()))return a.get().url();
  }
  var m=OfficialMinasTollLocations.find(t);
  if(m.isPresent()&&sameCoordinate(t.latitude(),m.get().lat())&&sameCoordinate(t.longitude(),m.get().lon()))return m.get().source();
  if(OfficialNova381Catalog.hasRule(t))return OfficialNova381Catalog.URL;
  if(OfficialAnchietaImigrantesCatalog.hasMappedLocation(t))return OfficialAnchietaImigrantesCatalog.MAP_SOURCE;
  return "";
 }
 public static Rule rule(NationalTollCatalog.Toll t,LocalDate day){
  if(TollSemantics.kind(t)==TollSemantics.Kind.NON_CHARGE||t.carExempt())return Rule.NON_CHARGE;
  if(ArtespFreeFlowTables.sectionReference(t,day).isPresent()||TollSemantics.kind(t)==TollSemantics.Kind.FREE_FLOW&&OfficialDutraFreeFlow.metroPortal(t))return Rule.SECTION;
  if(OfficialRioSantosFreeFlow.hasRule(t)||t.tariffs().containsKey("via_lagos_feriado"))return Rule.TIME_WINDOW;
  if(TollSemantics.kind(t)==TollSemantics.Kind.PHYSICAL||FixedFreeFlowRules.hasFixedRule(t))return Rule.FIXED;
  return Rule.UNKNOWN;
 }
 private static Row inspect(NationalTollCatalog.Toll original,LocalDate day,OfficialArtespLocations artesp,boolean duplicate,List<FundamentalProofLedger.Proof> proofs){
  var t=original.at(day);var f=new EnumMap<Dimension,Fact>(Dimension.class);
  boolean coords=coordinate(t.latitude(),true)&&coordinate(t.longitude(),false);
  String geo=locationSource(t,artesp);
  var geoProof=FundamentalProofLedger.find(proofs,Dimension.GEOGRAPHY,original,day);
  var roadProof=FundamentalProofLedger.find(proofs,Dimension.ROAD,original,day);
  var calcProof=FundamentalProofLedger.find(proofs,Dimension.CALCULATION,original,day);
  f.put(Dimension.GEOGRAPHY,!geo.isEmpty()?fact(State.VERIFIED,"Localização publicada, ainda exige geometria da rota",geo):
   coords&&geoProof.isPresent()?fact(State.VERIFIED,"Localização revisada independentemente",geoProof.get().source().toString()):
   coords?fact(State.INCOMPLETE,"Coordenadas sem comprovação geográfica independente"):
    fact(State.MISSING,"Coordenadas ausentes ou inválidas"));
  boolean road=!t.road().isBlank()&&!t.uf().isBlank()&&!t.name().isBlank()&&!t.concession().isBlank();
  boolean dir=direction(t.direction());
  f.put(Dimension.ROAD,!road?fact(State.MISSING,"Identidade rodoviária incompleta"):
   dir&&f.get(Dimension.GEOGRAPHY).state()==State.VERIFIED&&roadProof.isPresent()?
    fact(State.VERIFIED,"Sentido e ligação à malha revisados",roadProof.get().source().toString()):
    fact(State.INCOMPLETE,"Conferir sentido, acessos e ligação à malha",geo,t.sourceUrl()));
  boolean official=official(t);
  boolean price=official&&(t.verifiedTariff(1,day)!=null||t.carExempt()&&t.validFrom()!=null&&!day.isBefore(t.validFrom())&&
   (t.validTo()==null||!day.isAfter(t.validTo())));
  f.put(Dimension.TARIFF,price?fact(State.VERIFIED,t.carExempt()?"Isenção de automóvel":"Tarifa integral de automóvel na vigência",t.sourceUrl()):
   fact(State.INCOMPLETE,"Tarifa por categoria e vigência a confirmar",t.sourceUrl()));
  boolean regulated=responsibleAuthority(t);
  f.put(Dimension.REGULATION,regulated?fact(State.VERIFIED,"Ato da autoridade identificado",t.sourceUrl()):
   fact(t.regulator().isBlank()?State.MISSING:State.INCOMPLETE,"Confirmar competência e ato da autoridade"));
  f.put(Dimension.DOCUMENTS,official&&t.validFrom()!=null?fact(State.VERIFIED,"Fonte e início de vigência registrados",t.sourceUrl()):
   fact(State.INCOMPLETE,"Fonte oficial ou vigência documental insuficiente",t.sourceUrl()));
  Rule rule=rule(original,day);
  boolean fixedReady=rule==Rule.FIXED&&price;
  boolean timeReady=rule==Rule.TIME_WINDOW&&price&&
    (OfficialRioSantosFreeFlow.hasRule(original)&&day.getYear()==2026||t.tariffs().containsKey("via_lagos_feriado"));
  boolean reviewedSection=rule==Rule.SECTION&&official&&calcProof.isPresent()&&
   (ArtespFreeFlowTables.sectionReference(original,day).isPresent()||OfficialDutraFreeFlow.metroPortal(original));
  f.put(Dimension.CALCULATION,reviewedSection?fact(State.VERIFIED,"Regra por trecho revisada; exige entrada e saída",calcProof.get().source().toString()):
   fixedReady||timeReady?fact(State.VERIFIED,"Regra implementada para a vigência",t.sourceUrl()):
   fact(State.INCOMPLETE,rule==Rule.SECTION?"Confirmar entrada e saída antes de cobrar":"Regra ou tarifa pendente"));
  boolean structural=road&&dir&&f.get(Dimension.GEOGRAPHY).state()==State.VERIFIED&&
   f.get(Dimension.ROAD).state()==State.VERIFIED&&official&&
   f.get(Dimension.TARIFF).state()==State.VERIFIED&&f.get(Dimension.CALCULATION).state()==State.VERIFIED&&
   f.get(Dimension.REGULATION).state()==State.VERIFIED;
  var audit=FundamentalProofLedger.find(proofs,Dimension.AUDIT,original,day);
  var test=FundamentalProofLedger.find(proofs,Dimension.TESTS,original,day);
  f.put(Dimension.AUDIT,duplicate?fact(State.MISSING,"Identificador repetido"):
   structural&&audit.isPresent()?fact(State.VERIFIED,"Revisão independente registrada",audit.get().source().toString()):
   structural?fact(State.INCOMPLETE,"Campos rastreáveis; revisão independente pendente",t.sourceUrl()):
    fact(State.INCOMPLETE,"Auditoria aguarda identidade, fonte, tarifa e regra"));
  boolean fixture=ReferenceCases.matches(t);
  f.put(Dimension.TESTS,test.isPresent()?fact(State.VERIFIED,"Rota revisada · "+test.get().caseId(),test.get().source().toString()):
   fixture?fact(State.INCOMPLETE,"Caso de contrato registrado; homologação da rota pendente"):
   fact(State.MISSING,"Sem caso de referência específico registrado"));
  return new Row(t.id(),t.uf(),t.road(),t.kmMeters(),rule,f);
 }
 private static URI safeUri(String s){try{return URI.create(s);}catch(RuntimeException e){return null;}}
 public static Report inspect(NationalTollCatalog.Catalog catalog,LocalDate day,OfficialArtespLocations artesp){
  return inspect(catalog,day,artesp,List.of());
 }
 public static Report inspect(NationalTollCatalog.Catalog catalog,LocalDate day,OfficialArtespLocations artesp,
                              List<FundamentalProofLedger.Proof> proofs){
  Objects.requireNonNull(catalog);Objects.requireNonNull(day);Objects.requireNonNull(proofs);
  var counts=new HashMap<String,Integer>();for(var t:catalog.tolls())counts.merge(t.id(),1,Integer::sum);
  var rows=new ArrayList<Row>();
  for(var t:catalog.tolls())if(CoveragePriority.primary(t.uf())&&TollSemantics.active(t)&&
     TollSemantics.kind(t)!=TollSemantics.Kind.NON_CHARGE)
   rows.add(inspect(t,day,artesp,counts.get(t.id())>1,proofs));
  return new Report(day,rows);
 }
 public static String summary(Report report){
  var out=new StringBuilder("Base fundamental · ").append(report.day()).append("\n");
  for(String uf:CoveragePriority.PRIMARY){
   out.append("\n").append(uf).append(" · ").append(report.total(uf)).append(" registros ativos\n");
   for(var d:Dimension.values())out.append(label(d)).append(" · ").append(report.count(uf,d,State.VERIFIED))
    .append(" comprovados, ").append(report.count(uf,d,State.INCOMPLETE)).append(" incompletos, ")
    .append(report.count(uf,d,State.MISSING)).append(" ausentes\n");
  }
  return out.append("\nA verificação de cada passagem e a homologação de rotas são independentes.").toString();
 }
 public static String label(Dimension d){return switch(d){
  case GEOGRAPHY->"Geografia";case ROAD->"Malha rodoviária";case TARIFF->"Tarifas";
  case REGULATION->"Regulação";case DOCUMENTS->"Documentos";case CALCULATION->"Cálculo";
  case AUDIT->"Auditoria";case TESTS->"Testes";};}
 public static Collaboration.Specialist owner(Dimension d){return switch(d){
  case GEOGRAPHY,ROAD->Collaboration.Specialist.CARTOGRAFO;
  case TARIFF,REGULATION,DOCUMENTS->Collaboration.Specialist.PESQUISADOR;
  case CALCULATION->Collaboration.Specialist.PASCAL;
  case AUDIT->Collaboration.Specialist.ARGOS;
  case TESTS->Collaboration.Specialist.NEXUS;
 };}
 public static String describe(Row row){
  var out=new StringBuilder(row.road()).append(" / ").append(row.uf()).append(" km ").append(row.km()/1000.0)
   .append("\nRegra · ").append(row.rule()).append("\n");
  for(var d:Dimension.values()){
   var f=row.facts().get(d);out.append("\n").append(label(d)).append(" · ").append(f.state())
    .append(" · ").append(owner(d)).append("\n").append(f.detail());
   for(String u:f.sources())out.append("\n").append(u);
   out.append("\n");
  }
  return out.toString();
 }
 /** Researchable gaps only. Tests and route audits require separate work. */
 public static List<String> researchGaps(Row row){
  return row.gaps().stream().filter(d->d!=Dimension.AUDIT&&d!=Dimension.TESTS)
   .map(d->"BASE_"+d.name()).toList();
 }
}
