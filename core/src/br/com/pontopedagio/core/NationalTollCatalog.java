package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Catálogo nacional normalizado de praças, cobrança e tarifas.
 *
 * A posição física vem da ANTT quando disponível; as tarifas podem vir de
 * fontes oficiais estaduais/operadoras ou de uma fonte auxiliar nacional.
 * Cada linha conserva a fonte e a data de coleta para auditoria.
 */
public final class NationalTollCatalog {
 private NationalTollCatalog(){}

 public enum SourceKind {
  OFFICIAL_ANTT, OFFICIAL_STATE, OFFICIAL_OPERATOR, AUXILIARY, USER
 }

 public record Toll(
  String id,
  String name,
  String concession,
  String road,
  String uf,
  String municipality,
  int kmMeters,
  String latitude,
  String longitude,
  String regulator,
  String direction,
  String type,
  String status,
  Map<String,BigDecimal> tariffs,
  LocalDate validFrom,
  LocalDate validTo,
  SourceKind sourceKind,
  String sourceUrl,
  Instant retrievedAt,
  List<TariffRevisionLedger.Revision> revisions,
  List<StateTariffControls.Hold> holds
 ){
  public Toll(String id,String name,String concession,String road,String uf,String municipality,int kmMeters,
   String latitude,String longitude,String regulator,String direction,String type,String status,
   Map<String,BigDecimal> tariffs,LocalDate validFrom,LocalDate validTo,SourceKind sourceKind,String sourceUrl,Instant retrievedAt,
   List<TariffRevisionLedger.Revision> revisions){
   this(id,name,concession,road,uf,municipality,kmMeters,latitude,longitude,regulator,direction,type,status,
    tariffs,validFrom,validTo,sourceKind,sourceUrl,retrievedAt,revisions,List.of());
  }
  public Toll(String id,String name,String concession,String road,String uf,String municipality,int kmMeters,
   String latitude,String longitude,String regulator,String direction,String type,String status,
   Map<String,BigDecimal> tariffs,LocalDate validFrom,LocalDate validTo,SourceKind sourceKind,String sourceUrl,Instant retrievedAt){
   this(id,name,concession,road,uf,municipality,kmMeters,latitude,longitude,regulator,direction,type,status,
    tariffs,validFrom,validTo,sourceKind,sourceUrl,retrievedAt,List.of());
  }
  public Toll{
   id=blank(id)?identityOf(name,road,uf,kmMeters,municipality):id.strip();
   name=clean(name);concession=clean(concession);road=clean(road);
   uf=clean(uf).toUpperCase(Locale.ROOT);municipality=clean(municipality);
   latitude=clean(latitude);longitude=clean(longitude);
   regulator=clean(regulator);direction=clean(direction);type=clean(type);
   status=clean(status);sourceUrl=clean(sourceUrl);
   tariffs=tariffs==null?Map.of():Map.copyOf(tariffs);
   sourceKind=sourceKind==null?SourceKind.AUXILIARY:sourceKind;
   retrievedAt=retrievedAt==null?Instant.EPOCH:retrievedAt;
   revisions=List.copyOf(revisions==null?List.of():revisions);
   holds=List.copyOf(holds==null?List.of():holds);
   if(kmMeters<0)throw new IllegalArgumentException("KM inválido");
  }
  public boolean hasTariff(){return tariffs.keySet().stream().anyMatch(key->!key.equals(TollSemantics.CAR_EXEMPTION_MARKER));}
  /** Tarifa cheia de automóvel/passeio. Nunca usa outra categoria como substituta. */
  public BigDecimal carTariff(){return categoryTariff(1);}
  public BigDecimal categoryTariff(int category){
   if(category<1)return null;
   var keys=category==1?List.of("categoria_1","categoria_1_automovel","1","carro","automovel"):
     List.of("categoria_"+category,Integer.toString(category));
   for(String key:keys)if(tariffs.containsKey(key))return tariffs.get(key);
   return null;
  }
  public LocalDate evidenceDate(){
   return retrievedAt.atZone(java.time.ZoneId.of("America/Sao_Paulo")).toLocalDate();
  }
  private boolean hasStateCalendar(){
   return sourceUrl.equals(OfficialStateTollLocations.VIA_LAGOS_TARIFF)&&tariffs.containsKey("via_lagos_feriado");
  }
  public BigDecimal verifiedTariff(int category,LocalDate date){
   if((!revisions.isEmpty()||!holds.isEmpty()||hasStateCalendar())&&date!=null){var resolved=at(date);if(resolved!=this)return resolved.verifiedTariff(category,date);}
   if(date==null||validFrom==null||date.isBefore(validFrom)||(validTo!=null&&date.isAfter(validTo))
     ||retrievedAt.equals(Instant.EPOCH)||sourceUrl.isBlank()||!Set.of(SourceKind.OFFICIAL_ANTT,SourceKind.OFFICIAL_STATE,SourceKind.OFFICIAL_OPERATOR).contains(sourceKind))
    return null;
   return categoryTariff(category);
  }
  /** Materializes the tariff effective on the requested date. */
  public Toll at(LocalDate date){
   if(date==null)return this;
   var activeHold=holds.stream().filter(h->!date.isBefore(h.from())&&(h.through()==null||!date.isAfter(h.through()))).findFirst();
   if(activeHold.isPresent()){
    var hold=activeHold.get();
    return new Toll(id,name,concession,road,uf,municipality,kmMeters,latitude,longitude,regulator,direction,type,status,
     Map.of(),hold.from(),null,SourceKind.AUXILIARY,hold.source().toString(),hold.observed(),List.of(),List.of());
   }
   var revision=revisions.stream().filter(r->!r.from().isAfter(date))
    .max(Comparator.comparing(TariffRevisionLedger.Revision::from));
   if(revision.isEmpty()){
    if(hasStateCalendar()&&validFrom!=null&&!date.isBefore(validFrom)&&(validTo==null||!date.isAfter(validTo))){
     var price=StateTariffCalendar.price(date,carTariff(),tariffs.get("via_lagos_feriado"));
     return new Toll(id,name,concession,road,uf,municipality,kmMeters,latitude,longitude,regulator,direction,type,status,
      price==null?Map.of():Map.of("categoria_1",price),validFrom,validTo,sourceKind,sourceUrl,retrievedAt,List.of(),List.of());
    }
    return this;
   }
   var r=revision.get();
   var price=r.holidayPrice()==null?r.price():StateTariffCalendar.price(date,r.price(),r.holidayPrice());
   return new Toll(id,name,concession,road,uf,municipality,kmMeters,latitude,longitude,regulator,direction,type,status,
    price==null?Map.of():Map.of("categoria_1",price),r.from(),r.through(),(ArtespPublicationReader.allowed(r.source())||StateTariffReader.allowed(r.source()))?
     NationalTollCatalog.SourceKind.OFFICIAL_STATE:NationalTollCatalog.SourceKind.OFFICIAL_ANTT,
    r.source().toString(),r.observed(),List.of());
  }
  /** Historical reference for the local lookup UI only, never evidence for the requested date. */
  public BigDecimal lastKnownOfficialTariff(int category,LocalDate date){
   if((!revisions.isEmpty()||!holds.isEmpty()||hasStateCalendar())&&date!=null){var resolved=at(date);if(resolved!=this)return resolved.lastKnownOfficialTariff(category,date);}
   var collected=evidenceDate();
   if(date==null||!date.isAfter(collected)||(validTo!=null&&date.isAfter(validTo)))return null;
   return verifiedTariff(category,collected);
  }
  /** Categoria 1 explicitamente livre de cobrança; não é uma tarifa fictícia de R$ 0. */
  public boolean carExempt(){return TollSemantics.carExempt(this);}
  public boolean carChargeResolved(){return carTariff()!=null||carExempt();}
 }

 public record Catalog(
  List<Toll> tolls,
  Instant retrievedAt,
  int rejected,
  Set<String> coveredUfs
 ){
  public Catalog{
   tolls=List.copyOf(tolls);
   retrievedAt=retrievedAt==null?Instant.EPOCH:retrievedAt;
   coveredUfs=Set.copyOf(coveredUfs==null?Set.of():coveredUfs);
   if(rejected<0)throw new IllegalArgumentException("rejeitados inválidos");
  }
  public long withTariff(){return tolls.stream().filter(Toll::hasTariff).count();}
  /** Conta somente as praças com tarifa explícita de automóvel/passeio. */
  public long withCarTariff(){return tolls.stream().filter(t->t.carTariff()!=null).count();}
  public record RadiusCoverage(int withCoordinates,int withinRadius,int withinRadiusWithCarTariff,int withoutCoordinates){
   public RadiusCoverage{
    if(withCoordinates<0||withinRadius<0||withinRadiusWithCarTariff<0||withoutCoordinates<0||withinRadius>withCoordinates||withinRadiusWithCarTariff>withinRadius)
     throw new IllegalArgumentException("cobertura de raio inválida");
   }
  }
  /**
   * Mede o recorte geográfico sem ocultar registros que chegaram sem coordenada.
   * Estes registros continuam no catálogo e podem ser usados por rota/rodovia.
   */
  public RadiusCoverage radiusCoverage(double latitude,double longitude,double radiusKm){
   if(!validLatitude(latitude)||!validLongitude(longitude)||!Double.isFinite(radiusKm)||radiusKm<0)
    throw new IllegalArgumentException("centro ou raio inválido");
   int withCoordinates=0,withinRadius=0,withinRadiusWithCarTariff=0,withoutCoordinates=0;
   for(Toll toll:tolls){
    Double tollLatitude=parseCoordinateForRadius(toll.latitude(),true);
    Double tollLongitude=parseCoordinateForRadius(toll.longitude(),false);
    if(tollLatitude==null||tollLongitude==null){withoutCoordinates++;continue;}
    withCoordinates++;
    if(greatCircleKm(latitude,longitude,tollLatitude,tollLongitude)<=radiusKm){
     withinRadius++;
     if(toll.carTariff()!=null)withinRadiusWithCarTariff++;
    }
   }
   return new RadiusCoverage(withCoordinates,withinRadius,withinRadiusWithCarTariff,withoutCoordinates);
  }
  public boolean nationalCoverage(){return coveredUfs.containsAll(ALL_UFS);}
 }

 public record ParseResult(Catalog catalog,int rawRows,int rejected){
  public ParseResult{
   Objects.requireNonNull(catalog);
   if(rawRows<0||rejected<0)throw new IllegalArgumentException("contagem inválida");
  }
 }

 public static final Set<String> ALL_UFS=Set.of(
  "AC","AL","AP","AM","BA","CE","DF","ES","GO","MA","MT","MS","MG",
  "PA","PB","PR","PE","PI","RJ","RN","RS","RO","RR","SC","SP","SE","TO"
 );

 private static final Pattern KM=Pattern.compile("(?i)(?:km\\s*)?([0-9]{1,4}(?:[.,][0-9]{1,3})?)");
 private static final Pattern KM_PLUS=Pattern.compile("(?i)([0-9]{1,4})\\s*[+]\\s*([0-9]{1,3})");

 private static boolean validLatitude(double value){return Double.isFinite(value)&&value>=-90d&&value<=90d;}
 private static boolean validLongitude(double value){return Double.isFinite(value)&&value>=-180d&&value<=180d;}
 private static Double parseCoordinateForRadius(String raw,boolean latitude){
  if(raw==null||raw.isBlank())return null;
  try{
   double value=Double.parseDouble(raw.strip().replace(',','.'));
   return latitude?validLatitude(value)?value:null:validLongitude(value)?value:null;
  }catch(NumberFormatException ignored){return null;}
 }
 private static double greatCircleKm(double latitudeA,double longitudeA,double latitudeB,double longitudeB){
  double latA=Math.toRadians(latitudeA),latB=Math.toRadians(latitudeB);
  double dLat=latB-latA,dLon=Math.toRadians(longitudeB-longitudeA);
  double haversine=Math.sin(dLat/2d)*Math.sin(dLat/2d)+Math.cos(latA)*Math.cos(latB)*Math.sin(dLon/2d)*Math.sin(dLon/2d);
  return 6371.0088d*2d*Math.asin(Math.min(1d,Math.sqrt(haversine)));
 }

 public static ParseResult parsePedagioInfo(String raw,Instant retrievedAt,String sourceUrl){
  Objects.requireNonNull(raw);Objects.requireNonNull(retrievedAt);
  if(raw.length()>16_000_000)throw new IllegalArgumentException("resposta extensa");
  Object root=new RoutingClient.Json(raw).read();
  List<?> records=records(root);
  if(records.isEmpty())throw new IllegalArgumentException("API sem registros");
  Map<String,Builder> grouped=new LinkedHashMap<>();
  int rejected=0;
  for(Object value:records){
   if(!(value instanceof Map<?,?> map)){rejected++;continue;}
   Map<String,Object> row=normalizeMap(map);
   try{
    String name=first(row,"praca","praca_de_pedagio","nome","nome_da_praca","plaza");
    String road=road(first(row,"rodovia","road","br","estrada"));
    String uf=first(row,"uf","estado","state").toUpperCase(Locale.ROOT);
    String municipality=first(row,"municipio","municipal","cidade","city");
    int km=readKm(first(row,"km_m","km","quilometro","quilometragem","localizacao_raw","localizacao"));
    if(name.isBlank()||road.isBlank()||!ALL_UFS.contains(uf)||km<0)throw new IllegalArgumentException("identidade incompleta");
    String key=identityOf(name,road,uf,km,municipality);
    Builder builder=grouped.computeIfAbsent(key,k->new Builder(name,road,uf,municipality,km,retrievedAt));
    builder.concession=first(row,"concessionaria","concession","grupo_controlador","operadora");
    String latitude=first(row,"latitude","lat","latitude_decimal","lat_decimal");
    String longitude=first(row,"longitude","lon","lng","longitude_decimal","lon_decimal");
    if(builder.latitude.isBlank()&&!latitude.isBlank())builder.latitude=latitude;
    if(builder.longitude.isBlank()&&!longitude.isBlank())builder.longitude=longitude;
    builder.regulator=first(row,"orgao_regulador","regulador","esfera");
    builder.direction=first(row,"sentido","direcao","direction");
    builder.type=first(row,"tipo","tipo_de_cobranca","forma_de_cobranca","modalidade");
    builder.type=TollSemantics.normalizedType(builder.name,builder.type);
    builder.status=first(row,"situacao","status");
    if(builder.status.isBlank())builder.status="Ativa";
    builder.sourceUrl=first(row,"fonte_url","source_url","fonte","url");
    if(builder.sourceUrl.isBlank())builder.sourceUrl=sourceUrl;
    builder.kind=kindFromSource(builder.sourceUrl,sourceUrl.contains("pedagio.info")?SourceKind.AUXILIARY:SourceKind.OFFICIAL_OPERATOR);
    builder.validFrom=readDate(first(row,"vigencia","data_referencia","valid_from","inicio_vigencia"));
    builder.validTo=readDate(first(row,"fim_vigencia","valid_to"));
    String category=category(row);
    BigDecimal tariffValue=readMoney(first(row,"valor_rs","valor","tarifa","preco","price"));
    boolean exempt=truthy(first(row,"isento","exempt"));
    if(!category.isBlank()&&exempt&&category.equals("categoria_1"))builder.tariffs.put(TollSemantics.CAR_EXEMPTION_MARKER,BigDecimal.ZERO);
    else if(!category.isBlank()&&tariffValue!=null)builder.tariffs.put(category,tariffValue);
   }catch(RuntimeException ex){rejected++;}
  }
  List<Toll> out=grouped.values().stream().map(Builder::build).toList();
  Set<String> ufs=new LinkedHashSet<>();out.forEach(t->ufs.add(t.uf()));
  return new ParseResult(new Catalog(out,retrievedAt,rejected,ufs),records.size(),rejected);
 }


 /** Leitura da base estruturada que consolida ANTT e ARTESP com a fonte original por praça. */
 public static ParseResult parseTeraserv(String raw,Instant retrievedAt,String sourceUrl){
  Objects.requireNonNull(raw);Objects.requireNonNull(retrievedAt);
  if(raw.length()>16_000_000)throw new IllegalArgumentException("resposta extensa");
  Object root=new RoutingClient.Json(raw).read();
  if(!(root instanceof Map<?,?> rootMap))throw new IllegalArgumentException("estrutura Teraserv desconhecida");
  Object candidate=rootMap.get("pracas");
  if(!(candidate instanceof List<?> records)||records.isEmpty())throw new IllegalArgumentException("fonte sem praças");
  Map<String,Builder> grouped=new LinkedHashMap<>();
  int rejected=0;
  for(Object value:records){
   if(!(value instanceof Map<?,?> map)){rejected++;continue;}
   Map<String,Object> row=normalizeMap(map);
   try{
    String name=first(row,"praca","nome","plaza");
    String road=road(first(row,"rodovia","road","br","estrada"));
    String uf=first(row,"uf","estado","state").toUpperCase(Locale.ROOT);
    String municipality=first(row,"municipio","municipal","cidade","city");
    int km=readKm(first(row,"km","km_m","quilometro","localizacao_raw","localizacao"));
    if(name.isBlank()||road.isBlank()||!ALL_UFS.contains(uf)||km<0)throw new IllegalArgumentException("identidade incompleta");
    String key=identityOf(name,road,uf,km,municipality);
    Builder builder=grouped.computeIfAbsent(key,k->new Builder(name,road,uf,municipality,km,retrievedAt));
    builder.concession=first(row,"concessao","concessionaria","concession","operadora");
    String latitude=first(row,"latitude","lat","latitude_decimal","lat_decimal");
    String longitude=first(row,"longitude","lon","lng","longitude_decimal","lon_decimal");
    if(builder.latitude.isBlank()&&!latitude.isBlank())builder.latitude=latitude;
    if(builder.longitude.isBlank()&&!longitude.isBlank())builder.longitude=longitude;
    builder.regulator=first(row,"regulador","orgao_regulador","esfera");
    builder.direction=first(row,"sentido","direcao","direction");
    builder.type=TollSemantics.normalizedType(builder.name,
     truthy(first(row,"free_flow","fluxo_livre"))?"Free Flow":"Praça física");
    builder.status=first(row,"situacao","status");
    if(builder.status.isBlank())builder.status="Ativa";
    builder.sourceUrl=first(row,"fonte","fonte_url","source_url","url");
    if(builder.sourceUrl.isBlank())builder.sourceUrl=sourceUrl;
    builder.kind=kindFromSource(builder.sourceUrl,SourceKind.AUXILIARY);
    builder.validFrom=readDate(first(row,"tarifa_data","data_referencia","valid_from","vigencia"));
    Object tariffRows=row.get("tarifas");
    if(tariffRows instanceof List<?> tariffs)for(Object tariffRow:tariffs)if(tariffRow instanceof Map<?,?> tariffMap){
     Map<String,Object> tariff=normalizeMap(tariffMap);
     String category=teraservCategory(tariff);
     BigDecimal amount=readMoney(first(tariff,"valor","valor_rs","tarifa","preco","price"));
     boolean exempt=truthy(first(tariff,"isento","exempt"));
     if(category.equals("categoria_1")&&exempt)builder.tariffs.putIfAbsent(TollSemantics.CAR_EXEMPTION_MARKER,BigDecimal.ZERO);
     else if(!category.isBlank()&&amount!=null)builder.tariffs.putIfAbsent(category,amount);
    }
    BigDecimal car=readMoney(first(row,"tarifa_automovel","tarifa_carro","valor_automovel"));
    if(car!=null)builder.tariffs.put("categoria_1",car);
   }catch(RuntimeException ex){rejected++;}
  }
  List<Toll> out=grouped.values().stream().map(Builder::build).toList();
  Set<String> ufs=new LinkedHashSet<>();out.forEach(t->ufs.add(t.uf()));
  return new ParseResult(new Catalog(out,retrievedAt,rejected,ufs),records.size(),rejected);
 }

 private static String teraservCategory(Map<String,Object> row){
  String raw=first(row,"categoria","category","classe");
  String normalized=NationalPlazaCatalog.norm(raw);
  if(normalized.contains("passeio")||normalized.contains("automovel"))return "categoria_1";
  String digits=raw.replaceAll("[^0-9]","");
  if(!digits.isBlank())return "categoria_"+digits;
  if(normalized.equals("eixo"))return "eixo";
  if(normalized.contains("moto"))return "moto";
  return normalized;
 }

 public static Catalog fromAntt(NationalPlazaCatalog.Catalog source,String sourceUrl){
  Objects.requireNonNull(source);
  List<Toll> rows=new ArrayList<>();
  for(var p:source.plazas()){
   rows.add(new Toll(
    identityOf(p.name(),p.road(),p.uf(),p.kmMeters(),p.municipality()),
    p.name(),p.concession(),p.road(),p.uf(),p.municipality(),p.kmMeters(),p.latitude(),p.longitude(),
    "ANTT",p.direction(),TollSemantics.normalizedType(p.name(),p.lane()),p.status().name(),Map.of(),
    null,p.deactivation(),SourceKind.OFFICIAL_ANTT,sourceUrl,source.retrievedAt()));
  }
  Set<String> ufs=new LinkedHashSet<>();rows.forEach(t->ufs.add(t.uf()));
  return new Catalog(rows,source.retrievedAt(),source.rejected(),ufs);
 }

 public static Catalog merge(Collection<Catalog> catalogs,Instant retrievedAt){
  Map<String,Toll> merged=new LinkedHashMap<>();
  int rejected=0;
  for(Catalog catalog:catalogs)if(catalog!=null){
   rejected+=catalog.rejected();
   for(Toll incoming:catalog.tolls()){
    String key=identity(incoming);
    Toll existing=merged.get(key);
    if(existing==null){merged.put(key,incoming);continue;}
    Map<String,BigDecimal> tariffs=new LinkedHashMap<>(existing.tariffs());
    tariffs.putAll(incoming.tariffs());
    boolean incomingRicher=incoming.hasTariff()&&!existing.hasTariff();
    Toll base=incomingRicher?incoming:existing;
    String sources=joinSources(existing.sourceUrl(),incoming.sourceUrl());
    SourceKind kind=incomingRicher?incoming.sourceKind():existing.sourceKind();
    merged.put(key,new Toll(base.id(),prefer(base.name(),existing.name()),prefer(base.concession(),existing.concession()),
     prefer(base.road(),existing.road()),prefer(base.uf(),existing.uf()),prefer(base.municipality(),existing.municipality()),
     base.kmMeters(),prefer(incoming.latitude(),existing.latitude()),prefer(incoming.longitude(),existing.longitude()),
     prefer(base.regulator(),existing.regulator()),prefer(base.direction(),existing.direction()),
     prefer(base.type(),existing.type()),prefer(base.status(),existing.status()),tariffs,
     base.validFrom()!=null?base.validFrom():existing.validFrom(),base.validTo()!=null?base.validTo():existing.validTo(),
     kind,sources,retrievedAt));
   }
  }
  Set<String> ufs=new LinkedHashSet<>();merged.values().forEach(t->ufs.add(t.uf()));
  return new Catalog(new ArrayList<>(merged.values()),retrievedAt,rejected,ufs);
 }

 public static NationalPlazaCatalog.Catalog toPlazaCatalog(Catalog catalog){
  List<NationalPlazaCatalog.Plaza> rows=new ArrayList<>();
  for(Toll t:catalog.tolls()){
   NationalPlazaCatalog.Status status=switch(NationalPlazaCatalog.norm(t.status())){
    case "ativo","ativa","active"->NationalPlazaCatalog.Status.ACTIVE;
    case "inativo","inativa","inactive","desativado","desativada"->NationalPlazaCatalog.Status.INACTIVE;
    default->NationalPlazaCatalog.Status.UNKNOWN;
   };
   rows.add(new NationalPlazaCatalog.Plaza(t.concession(),t.name(),t.road(),t.uf(),t.kmMeters(),t.municipality(),
    t.type(),t.direction(),status,null,null,t.latitude(),t.longitude(),t.retrievedAt()));
  }
  return new NationalPlazaCatalog.Catalog(rows,catalog.rejected(),catalog.retrievedAt());
 }

 /** The app's consultation searches existing local records; it never calls a network source. */
 public static List<Toll> findLocal(Catalog catalog,String text,String uf){
  String state=clean(uf).toUpperCase(Locale.ROOT);
  if(!state.isEmpty()&&!ALL_UFS.contains(state))throw new IllegalArgumentException("UF inválida");
  String term=NationalPlazaCatalog.norm(clean(text));
  if(term.isEmpty()&&state.isEmpty())throw new IllegalArgumentException("Informe rodovia, praça ou UF");
  String roadQuery="";
  try{roadQuery=NationalPlazaCatalog.normalizeRoad(clean(text));}catch(IllegalArgumentException ignored){}
  if(roadQuery.isEmpty()){
   var ext=Pattern.compile("(?i)(MGC|CMG)[ -]?([0-9]{1,3})").matcher(clean(text));
   if(ext.matches())roadQuery=String.format(Locale.ROOT,"MGC-%03d",Integer.parseInt(ext.group(2)));
  }
  final String road=roadQuery;
  return catalog.tolls().stream().filter(t->state.isEmpty()||state.equals(t.uf())).filter(t->
   term.isEmpty()||(!road.isEmpty()&&road.equals(t.road()))||
   NationalPlazaCatalog.norm(t.name()+" "+t.municipality()+" "+t.concession()).contains(term))
   .sorted(Comparator.comparing(Toll::uf).thenComparing(Toll::road).thenComparingInt(Toll::kmMeters))
   .toList();
 }

 public static String identity(Toll toll){return identityOf(toll.name(),toll.road(),toll.uf(),toll.kmMeters(),toll.municipality());}

 public static String encode(Catalog catalog){
  StringBuilder out=new StringBuilder("PONTO_PEDAGIO_CATALOGO_V2\n");
  out.append(catalog.retrievedAt()).append('\n');
  for(Toll t:catalog.tolls()){
   String[] fields={t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),Integer.toString(t.kmMeters()),
    t.latitude(),t.longitude(),t.regulator(),t.direction(),t.type(),t.status(),tariffs(t.tariffs()),
    t.validFrom()==null?"":t.validFrom().toString(),t.validTo()==null?"":t.validTo().toString(),
    t.sourceKind().name(),t.sourceUrl(),t.retrievedAt().toString()};
   for(int i=0;i<fields.length;i++){if(i>0)out.append('\t');out.append(b64(fields[i]));}
   out.append('\n');
  }
  return out.toString();
 }

 public static Catalog decode(String encoded){
  String[] lines=encoded.split("\\n",-1);
  boolean legacy=lines.length>=2&&lines[0].equals("PONTO_PEDAGIO_CATALOGO_V1");
  boolean current=lines.length>=2&&lines[0].equals("PONTO_PEDAGIO_CATALOGO_V2");
  if(!legacy&&!current)throw new IllegalArgumentException("snapshot desconhecido");
  Instant retrieved=Instant.parse(lines[1].strip());
  List<Toll> rows=new ArrayList<>();int rejected=0;
  for(int i=2;i<lines.length;i++){
   if(lines[i].isBlank())continue;
   try{
    String[] f=lines[i].split("\\t",-1);if(f.length!=(legacy?17:19))throw new IllegalArgumentException("linha");
    String[] v=new String[f.length];for(int j=0;j<f.length;j++)v[j]=unb64(f[j]);
    if(legacy)rows.add(new Toll(v[0],v[1],v[2],v[3],v[4],v[5],Integer.parseInt(v[6]),"","",v[7],v[8],v[9],v[10],
     parseTariffs(v[11]),date(v[12]),date(v[13]),SourceKind.valueOf(v[14]),v[15],Instant.parse(v[16])));
    else rows.add(new Toll(v[0],v[1],v[2],v[3],v[4],v[5],Integer.parseInt(v[6]),v[7],v[8],v[9],v[10],v[11],v[12],
     parseTariffs(v[13]),date(v[14]),date(v[15]),SourceKind.valueOf(v[16]),v[17],Instant.parse(v[18])));
   }catch(RuntimeException ex){rejected++;}
  }
  Set<String> ufs=new LinkedHashSet<>();rows.forEach(t->ufs.add(t.uf()));
  return new Catalog(rows,retrieved,rejected,ufs);
 }

 private static final class Builder{
  final String name,road,uf,municipality;final int km;final Instant retrievedAt;
  String concession="",latitude="",longitude="",regulator="",direction="",type="",status="",sourceUrl="";SourceKind kind=SourceKind.AUXILIARY;
  Map<String,BigDecimal> tariffs=new LinkedHashMap<>();LocalDate validFrom,validTo;
  Builder(String n,String r,String u,String m,int k,Instant at){name=n;road=r;uf=u;municipality=m;km=k;retrievedAt=at;}
  Toll build(){return new Toll(identityOf(name,road,uf,km,municipality),name,concession,road,uf,municipality,km,latitude,longitude,regulator,direction,type,status,tariffs,validFrom,validTo,kind,sourceUrl,retrievedAt);}
 }

 private static List<?> records(Object root){
  if(root instanceof List<?> list)return list;
  if(!(root instanceof Map<?,?> map))return List.of();
  for(String key:List.of("resultados","results","tarifas","records","items","rows","data")){
   Object value=map.get(key);if(value instanceof List<?> list)return list;
   List<?> nested=records(value);if(!nested.isEmpty())return nested;
  }
  Object result=map.get("result");List<?> nested=records(result);if(!nested.isEmpty())return nested;
  for(Object value:map.values()){nested=records(value);if(!nested.isEmpty())return nested;}
  return List.of();
 }

 private static Map<String,Object> normalizeMap(Map<?,?> map){
  Map<String,Object> out=new LinkedHashMap<>();
  for(var e:map.entrySet())if(e.getKey()!=null)out.put(NationalPlazaCatalog.norm(String.valueOf(e.getKey())),e.getValue());
  return out;
 }
 private static String first(Map<String,Object> row,String... keys){
  for(String key:keys){Object value=row.get(NationalPlazaCatalog.norm(key));if(value!=null&&!String.valueOf(value).strip().isBlank())return String.valueOf(value).strip();}
  return "";
 }
 private static String road(String value){
  if(value.isBlank())return "";
  try{return NationalPlazaCatalog.normalizeRoad(value);}catch(RuntimeException ex){
   String normalized=value.toUpperCase(Locale.ROOT).replaceAll("\\s+","").replaceAll("([A-Z]{2})([0-9]{1,3})","$1-$2");
   try{return NationalPlazaCatalog.normalizeRoad(normalized);}catch(RuntimeException ignored){
    Matcher code=Pattern.compile("(?i)([A-Z]{2})[- ]?([0-9]{1,3})").matcher(value);
    if(code.find())try{return NationalPlazaCatalog.normalizeRoad(code.group(1)+"-"+code.group(2));}catch(RuntimeException ignoredAgain){}
    return "";
   }
  }
 }
 private static int readKm(String value){
  if(value==null||value.isBlank())return -1;
  Matcher plus=KM_PLUS.matcher(value);if(plus.find())return Integer.parseInt(plus.group(1))*1000+Integer.parseInt(plus.group(2));
  Matcher explicit=Pattern.compile("(?i)km\\s*([0-9]{1,4}(?:[.,][0-9]{1,3})?)").matcher(value);
  if(explicit.find())return new BigDecimal(explicit.group(1).replace(',','.')).movePointRight(3).intValue();
  Matcher m=KM.matcher(value);if(!m.find())return -1;
  return new BigDecimal(m.group(1).replace(',','.')).movePointRight(3).intValue();
 }
 private static BigDecimal readMoney(String value){
  if(value==null||value.isBlank())return null;
  String s=value.replaceAll("[^0-9,.-]","");if(s.isBlank())return null;
  if(s.contains(",")&&s.contains("."))s=s.replace(".","").replace(',','.');
  else if(s.contains(","))s=s.replace(',','.');
  try{return new BigDecimal(s).setScale(2,java.math.RoundingMode.HALF_UP);}catch(RuntimeException ex){return null;}
 }
 private static String category(Map<String,Object> row){
  Object numeric=row.get(NationalPlazaCatalog.norm("categoria_num"));
  if(numeric instanceof Number n)return "categoria_"+Integer.toString(n.intValue());
  String value=first(row,"categoria_num","categoria","category","classe");
  if(value.isBlank())return "";
  String digits=value.replaceAll("[^0-9]","");
  if(digits.endsWith("0")&&value.contains("."))digits=digits.substring(0,digits.length()-1);
  return digits.isBlank()?NationalPlazaCatalog.norm(value):"categoria_"+digits;
 }
 private static LocalDate readDate(String value){
  if(value==null||value.isBlank())return null;
  String v=value.strip();if(v.length()>=10&&v.substring(0,10).matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))try{return LocalDate.parse(v.substring(0,10));}catch(RuntimeException ignored){}
  try{return LocalDate.parse(v,DateTimeFormatter.ofPattern("dd/MM/uuuu"));}catch(RuntimeException ignored){return null;}
 }
 private static boolean truthy(String value){return Set.of("1","true","sim","yes","isento").contains(NationalPlazaCatalog.norm(value));}
 private static String tariffs(Map<String,BigDecimal> values){var out=new StringBuilder();for(var e:new TreeMap<>(values).entrySet()){if(out.length()>0)out.append(',');out.append(e.getKey()).append('=').append(e.getValue().toPlainString());}return out.toString();}
 private static Map<String,BigDecimal> parseTariffs(String value){var out=new LinkedHashMap<String,BigDecimal>();for(String part:value.split(",")){int ix=part.indexOf('=');if(ix<=0)continue;try{out.put(part.substring(0,ix),new BigDecimal(part.substring(ix+1)));}catch(RuntimeException ignored){}}return out;}
 private static String b64(String value){return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));}
 private static String unb64(String value){return new String(Base64.getDecoder().decode(value),StandardCharsets.UTF_8);}
 private static String identityOf(String name,String road,String uf,int km,String municipality){return NationalPlazaCatalog.norm(road)+"|"+uf+"|"+km+"|"+NationalPlazaCatalog.norm(name)+"|"+NationalPlazaCatalog.norm(municipality);}
 private static String joinSources(String a,String b){if(a.equals(b)||b.isBlank())return a;if(a.isBlank())return b;return a+" | "+b;}
 private static SourceKind kindFromSource(String source,SourceKind fallback){
  String value=source==null?"":source.toLowerCase(Locale.ROOT);
  if(value.contains("gov.br/antt")||value.contains("dados.antt.gov.br")||value.contains("anttlegis.antt.gov.br"))return SourceKind.OFFICIAL_ANTT;
  if(value.contains("artesp.sp.gov.br")||value.contains("agergs.rs.gov.br")||value.contains("agepar.pr.gov.br"))return SourceKind.OFFICIAL_STATE;
  return fallback;
 }
 private static String prefer(String a,String b){return a==null||a.isBlank()?b:a;}
 private static String clean(String v){return v==null?"":v.strip();}
 private static boolean blank(String v){return v==null||v.isBlank();}
 private static LocalDate date(String v){return v.isBlank()?null:LocalDate.parse(v);}
}
