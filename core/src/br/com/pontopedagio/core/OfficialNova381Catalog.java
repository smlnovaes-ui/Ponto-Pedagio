package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;

/** Nova 381 publishes one full-price tariff per electronic gantry in its public calculator. */
public final class OfficialNova381Catalog {
 private OfficialNova381Catalog(){}
 public static final String URL="https://nova381.com/wp-content/dados_main/pedagios.json";
 public static final String RULE_SOURCE="https://nova381.com/tarifas-e-descontos/";
 public static final Instant SNAPSHOT_AT=Instant.parse("2026-12-17T19:02:00Z");
 private record Site(String id,int operatorId,int oldKm,int km,String title,String lat,String lon){}
 private static final List<Site> SITES=List.of(
  new Site("nova381-p01",1,411850,411850,"PP 01 - Caeté","-19.743897","-43.615283"),
  new Site("nova381-p02",2,342270,345270,"PP 02 - João Monlevade","-19.853947","-43.132689"),
  new Site("nova381-p03",3,280150,280150,"PP 03 - Jaguaraçu","-19.609967","-42.766233"),
  new Site("nova381-p04",4,227500,227500,"PP 04 - Belo Oriente","-19.348241","-42.433174"),
  new Site("nova381-p05",5,176550,176550,"PP 05 - Governador Valadares","-19.028744","-42.147708")
 );
 private static final String[] CATEGORIES={"carro","caminhao_pequeno","carro_com_reboque","caminhao_medio",
  "carro_com_reboque_2_eixos","caminhao_grande_4_eixos","caminhao_grande_5_eixos",
  "caminhao_grande_6_eixos","caminhao_grande_7_eixos","caminhao_grande_8_eixos"};
 private static Optional<Site> site(NationalTollCatalog.Toll t){
  if(!t.road().equals("BR-381")||!t.uf().equals("MG")||!NationalPlazaCatalog.norm(t.concession()).equals("nova_381")||
    TollSemantics.kind(t)!=TollSemantics.Kind.FREE_FLOW||!TollSemantics.active(t))return Optional.empty();
  return SITES.stream().filter(s->{
   String city=s.title().substring(s.title().indexOf(" - ")+3);
   String expected="free_flow_"+NationalPlazaCatalog.norm(city)+"_p"+String.format(Locale.ROOT,"%02d",s.operatorId());
   boolean identity=s.id().equals(t.id())||(NationalPlazaCatalog.norm(t.name()).equals(expected)&&
    NationalPlazaCatalog.norm(t.municipality()).equals(NationalPlazaCatalog.norm(city)));
   return identity&&(s.km()==t.kmMeters()||s.oldKm()==t.kmMeters());
  }).findFirst();
 }
 public static boolean hasRule(NationalTollCatalog.Toll t){
  return site(t).filter(s->s.km()==t.kmMeters()&&t.sourceUrl().equals(URL)&&
   t.latitude().equals(s.lat())&&t.longitude().equals(s.lon())&&t.sourceKind()==NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR).isPresent();
 }
 /** Observe the live operator table as of the retrieval day. No earlier effective date is inferred. */
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog,String json,Instant observed){
  if(json==null||json.length()>100000)throw new IllegalArgumentException("Tabela Nova 381 inválida");
  Object parsed=new RoutingClient.Json(json).read();
  if(!(parsed instanceof Map<?,?> root)||!(root.get("status") instanceof Number status)||status.intValue()!=0||
    !(root.get("tolls") instanceof List<?> tolls)||tolls.size()!=SITES.size())throw new IllegalArgumentException("Tabela Nova 381 incompleta");
  var prices=new HashMap<Integer,Map<String,BigDecimal>>();
  for(Object obj:tolls){
   if(!(obj instanceof Map<?,?> r)||!(r.get("id") instanceof Number id)||!(r.get("status") instanceof Number siteStatus)||siteStatus.intValue()!=1)
    throw new IllegalArgumentException("Pórtico Nova 381 inválido");
   Site s=SITES.stream().filter(x->x.operatorId()==id.intValue()).findFirst().orElseThrow(()->new IllegalArgumentException("Pórtico desconhecido"));
   String desc=String.valueOf(r.get("description"));
   var km=Pattern.compile("(?i)Km\\s+(\\d{1,4}),(\\d{3})").matcher(desc);
   if(!s.title().equals(r.get("title"))||!desc.contains("BR-381")||!km.find()||
      Integer.parseInt(km.group(1))*1000+Integer.parseInt(km.group(2))!=s.km()||
      !s.lat().equals(String.valueOf(r.get("lat")))||!s.lon().equals(String.valueOf(r.get("lon"))))
    throw new IllegalArgumentException("Identidade ou localização Nova 381 divergente");
   var categories=new LinkedHashMap<String,BigDecimal>();
   for(int i=0;i<CATEGORIES.length;i++){
    if(!(r.get(CATEGORIES[i]) instanceof Number number))throw new IllegalArgumentException("Categoria Nova 381 ausente");
    var amount=new BigDecimal(number.toString());
    if(amount.signum()<=0||amount.scale()>2)throw new IllegalArgumentException("Tarifa Nova 381 inválida");
    // Only the passenger-car category has a confirmed mapping to the app's categories.
    categories.put(i==0?"categoria_1":"nova381_"+CATEGORIES[i],amount);
   }
   if(prices.putIfAbsent(s.operatorId(),categories)!=null)throw new IllegalArgumentException("Pórtico Nova 381 duplicado");
  }
  var rows=new ArrayList<NationalTollCatalog.Toll>();var matched=new HashSet<String>();
  LocalDate day=observed.atZone(ZoneId.of("America/Sao_Paulo")).toLocalDate();
  for(var t:catalog.tolls()){
   var match=site(t);
   if(match.isPresent()){
    var s=match.get();
    // An older bundled observation must never replace a newer operator observation.
    if(!matched.add(s.id()))continue;
    if((t.retrievedAt().isAfter(observed)&&t.verifiedTariff(1,t.evidenceDate())!=null)||
       (t.validFrom()!=null&&t.validFrom().isAfter(day))){rows.add(t);continue;}
    t=new NationalTollCatalog.Toll(s.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),s.km(),
     s.lat(),s.lon(),t.regulator(),"Crescente e Decrescente","Free Flow",t.status(),prices.get(s.operatorId()),
     day,null,NationalTollCatalog.SourceKind.OFFICIAL_OPERATOR,URL,observed);
   }rows.add(t);
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
}
