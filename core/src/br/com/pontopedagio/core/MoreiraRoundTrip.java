package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;

/** Reviewed, one-day Lorena/SJC QA adapter. Does not claim nationwide or historical coverage. */
public final class MoreiraRoundTrip {
 private MoreiraRoundTrip(){}
 public static final LocalDate DAY=LocalDate.of(2026,12,3);
 public static final String CATEGORY="Passeio (2 eixos)";
 public static final String TABLE=SourceDiscovery.DIRECTORY+"/ccr-rio-sp/tarifas-de-pedagio";
 public static final String GEO=SourceDiscovery.DIRECTORY+"/ccr-rio-sp/localizacao-das-pracas-de-pedagio";
 public static final String NOTICE="https://www.gov.br/antt/pt-br/assuntos/ultimas-noticias-antt/antt-aprova-reajuste-dos-pedagios-da-rio-sp-com-impacto-70-menor-que-a-inflacao";
 public static final String OPERATOR="https://rodovias.motiva.com.br/riosp/noticias/2026/agosto/pedagios-da-via-dutra-e-da-rio-santos-terao-novos-valores-a-part/";
 public static final String ACT="https://anttlegis.antt.gov.br/action/ActionDatalegis.php?acao=abrirTextoAto&cod_menu=9230&cod_modulo=623&link=S&numeroAto=00001053&orgao=SUROD/ANTT/MT&seqAto=000&tipo=DCS&valorAno=2026";
 public static final GeoRouteMatcher.Coordinate LORENA=new GeoRouteMatcher.Coordinate(-22.730,-45.122);
 public static final GeoRouteMatcher.Coordinate SJC=new GeoRouteMatcher.Coordinate(-23.189,-45.884);
 private static final Cartografo.Plaza P6=new Cartografo.Plaza("riosp.P06","Moreira César","BR-116","SP","Pindamonhangaba",86900,"RioSP",Cartografo.Kind.CABINE,Cartografo.Charge.BOTH,GEO);
 private static final long PASSAGE_TIME_TOLERANCE_SECONDS=Duration.ofMinutes(60).toSeconds();
 public interface Transport{String get(String url)throws IOException;}
 public record Leg(Cartografo.Crossing crossing, String traceHash){}
 public static final class Proposal {
  private final Intake owner;private final long revision;private final OpenRouting.Geometry outbound,inbound;private final List<ReportDocument.Passage> rows;private final String audit;
  private Proposal(Intake o,OpenRouting.Geometry a,OpenRouting.Geometry b,List<ReportDocument.Passage> rows,String audit){owner=o;revision=o.revision();outbound=a;inbound=b;this.rows=List.copyOf(rows);this.audit=audit;}
  public List<ReportDocument.Passage> rows(){return rows;}
  public String audit(){return audit;}
 }
 private static String plain(String s){return PonteEvidencePilot.plain(s);}
 private static long money(String a,String b){return Long.parseLong(a)*100+Long.parseLong(b);}
 private static long unique(String pattern,String text){
  var m=Pattern.compile(pattern,Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(text);
  if(!m.find())throw new IllegalArgumentException("Valor não localizado");long x=money(m.group(1),m.group(2));if(m.find())throw new IllegalArgumentException("Valor ambíguo");return x;
 }
 static long tableP6(String html){
  // Exact reviewed RioSP layout, including weekend columns. Never substitute weekday rates for FDS.
  var raw=AnttTableReader.parseRaw(html,Instant.now()).candidates();var six=raw.stream().filter(x->x.plazaNumber()==6).collect(java.util.stream.Collectors.toList());if(six.size()==1)return six.get(0).cents();if(six.size()>1)throw new IllegalArgumentException("P6 duplicada");
  String s=plain(html);String h="";for(int n=1;n<=10;n++)h+="Praça\\s+"+n+"\\s+";
  h+="(?:P|Praça\\s+)8\\s+FDS\\s*(?:\\[1\\]|1)?\\s+(?:P|Praça\\s+)9\\s+FDS\\s*(?:\\[1\\]|1)?\\s+(?:P|Praça\\s+)10\\s+FDS\\s*(?:\\[1\\]|1)?\\s+";
  var m=Pattern.compile(h+"1\\s+Automóvel,\\s+caminhonete\\s+e\\s+furgão\\s+2\\s+Simples\\s+1,0\\s+((?:(?:R\\$\\s*)?\\d{1,5},\\d{2}\\s+){13})",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(s);
  if(!m.find())throw new IllegalArgumentException("Tabela RioSP incompatível");
  var cells=Pattern.compile("(\\d{1,5}),(\\d{2})").matcher(m.group(1));var values=new ArrayList<Long>();while(cells.find())values.add(money(cells.group(1),cells.group(2)));
  if(m.find()||values.size()!=13)throw new IllegalArgumentException("Tabela RioSP ambígua");return values.get(5);
 }
 static List<Pesquisador.Evidence> evidence(String table,String geo,String notice,String operator,String act){
  String t=plain(table),g=plain(geo),n=plain(notice),o=plain(operator),a=plain(act);
  if(!t.contains("Atualizado em 05/11/2026")||!g.matches("(?is).*P06\\s+86\\+900\\s+Moreira César\\s+BR\\s*-?\\s*116\\s+SP.*")||
     !n.matches("(?is).*a partir de 1º de setembro.*")||!o.matches("(?is).*1º de setembro de 2026.*")||
     !a.matches("(?is).*DECISÃO SUROD Nº 1\\.053, DE 14 DE AGOSTO DE 2026.*categoria 1 de veículos.*zero hora do dia 01/09/2026.*"))throw new IllegalArgumentException("Vigência/identidade não confirmada");
  long v=tableP6(table);
  long nr=unique("P6\\s*\\(Moreira César/SP\\)\\s*:\\s*R\\$\\s*(\\d{1,5}),(\\d{2})",n);
  long op=unique("Moreira César\\s*\\(Pindamonhangaba/SP\\)\\s*[-–—]\\s*cobrança bidirecional\\s*[-–—]\\s*R\\$\\s*(\\d{1,5}),(\\d{2})",o);
  long ar=unique("para R\\$\\s*(\\d{1,5}),(\\d{2})\\s*\\([^)]*\\)\\s*na praça P6\\s*\\(Moreira César\\)",a);
  if(v!=nr||v!=op||v!=ar)throw new IllegalArgumentException("Fontes tarifárias divergentes");
  var out=new ArrayList<Pesquisador.Evidence>();for(var d:Cartografo.Direction.values()){
   out.add(new Pesquisador.Evidence(P6.id(),P6.concession(),CATEGORY,d,DAY,DAY.plusDays(1),v,Pesquisador.Authority.REGULATOR,TABLE,"Decisão 1053; "+ACT+" SHA-256 "+PonteEvidencePilot.digest(act)+"; tabela "+PonteEvidencePilot.digest(table)+"; "+NOTICE+" "+PonteEvidencePilot.digest(notice)+"; "+GEO+" "+PonteEvidencePilot.digest(geo),true,false));
   out.add(new Pesquisador.Evidence(P6.id(),P6.concession(),CATEGORY,d,DAY,DAY.plusDays(1),op,Pesquisador.Authority.CONCESSIONAIRE,OPERATOR,"Vigência 01/09/2026; SHA-256 "+PonteEvidencePilot.digest(operator),true,false));
  }return List.copyOf(out);
 }
 private static double dist(GeoRouteMatcher.Coordinate a,GeoRouteMatcher.Coordinate b){return Math.hypot(GeoRouteMatcher.x(a,b),GeoRouteMatcher.y(a,b));}
 private static boolean dutra(Object names){return names instanceof List<?> l&&l.stream().anyMatch(x->x instanceof String s&&(NationalPlazaCatalog.norm(s).contains("presidente_dutra")||NationalPlazaCatalog.norm(s).matches(".*\\bbr_?116\\b.*")||NationalPlazaCatalog.norm(s).matches(".*\\bbr116\\b.*")));}
 public static String traceRequest(OpenRouting.Geometry geometry){
  var sj=new StringJoiner(",","[","]");for(var c:geometry.points())sj.add("{\"lat\":"+c.lat()+",\"lon\":"+c.lon()+"}");
  return "{\"shape\":"+sj+",\"shape_match\":\"edge_walk\",\"costing\":\"auto\",\"filters\":{\"action\":\"include\",\"attributes\":[\"shape\",\"edge.names\",\"edge.toll\",\"edge.begin_shape_index\",\"edge.end_shape_index\",\"node.type\",\"node.elapsed_time\"]}}";
 }
 /** Known P06 identity only; a spatial neighbor alone never establishes a toll. */
 static GeoRouteMatcher.Coordinate directionalTarget(List<RouteCorridor.Candidate> hits,Cartografo.Direction direction){
  if(hits.isEmpty())throw new IllegalArgumentException("P06 fora do corredor");
  var byDir=new EnumMap<Cartografo.Direction,NationalPlazaCatalog.Plaza>(Cartografo.Direction.class);
  for(var h:hits){
   var p=h.plaza();var name=NationalPlazaCatalog.norm(p.name());var d=Cartografo.Direction.valueOf(p.direction().strip().toUpperCase(Locale.ROOT));
   if(h.repeated()||p.status()!=NationalPlazaCatalog.Status.ACTIVE||!p.road().equals("BR-116")||!p.uf().equals("SP")||!NationalPlazaCatalog.norm(p.concession()).equals("riosp")||!NationalPlazaCatalog.norm(p.municipality()).equals("pindamonhangaba")||Math.abs(p.kmMeters()-86900)>100||!name.equals(d==Cartografo.Direction.CRESCENTE?"moreira_cesar_sul":"moreira_cesar_norte"))
    throw new IllegalArgumentException("Praça adicional, repetida ou identidade incompatível");
   var previous=byDir.putIfAbsent(d,p);
   if(previous!=null&&!previous.equals(p))throw new IllegalArgumentException("Registros conflitantes no mesmo sentido");
  }
  var target=GeoRouteMatcher.coordinate(Optional.ofNullable(byDir.get(direction)).orElseThrow(()->new IllegalArgumentException("Sentido cobrado ausente"))).orElseThrow();
  for(var p:byDir.values())if(dist(target,GeoRouteMatcher.coordinate(p).orElseThrow())>500)throw new IllegalArgumentException("Praças fisicamente distintas");
  return target;
 }
 /** Projection on the confirmed Lorena -> SJC corridor axis. Not a generic compass mapping for other roads. */
 static boolean matchesDirection(GeoRouteMatcher.Coordinate before,GeoRouteMatcher.Coordinate after,boolean ida){
  double x=GeoRouteMatcher.x(before,after),y=GeoRouteMatcher.y(before,after);
  double ax=GeoRouteMatcher.x(LORENA,SJC),ay=GeoRouteMatcher.y(LORENA,SJC);
  double length=Math.hypot(x,y),axis=Math.hypot(ax,ay);
  if(length<120||axis==0)return false;
  double dot=(x*ax+y*ay)/(length*axis);
  return ida?dot>=0.5:dot<=-0.5;
 }
 public static Leg leg(OpenRouting.Geometry route,NationalPlazaCatalog.Catalog catalog,String trace,boolean ida){
  var hits=RouteCorridor.discover(route,catalog,DAY,150);
  var direction=ida?Cartografo.Direction.CRESCENTE:Cartografo.Direction.DECRESCENTE;
  var target=directionalTarget(hits,direction);
  if(trace.length()>4_000_000||!(new RoutingClient.Json(trace).read() instanceof Map<?,?> m)||!(m.get("shape") instanceof String shape)||!(m.get("edges") instanceof List<?> edges)||edges.isEmpty())throw new IllegalArgumentException("Trace inválido");
  var pts=OpenRouting.decode(shape);
  if(dist(pts.get(0),route.points().get(0))>50||dist(pts.get(pts.size()-1),route.points().get(route.points().size()-1))>50)throw new IllegalArgumentException("Trace diferente da rota selecionada");
  int last=0,booths=0,boothIndex=-1;double elapsed=-1,previous=-1;
  boolean nearDutra=false;
  for(var object:edges){
   if(!(object instanceof Map<?,?> e)||!(e.get("begin_shape_index") instanceof Number bi)||!(e.get("end_shape_index") instanceof Number ei))throw new IllegalArgumentException("Aresta incompleta");
   int b=bi.intValue(),end=ei.intValue();if(b!=last||end<b||end>=pts.size())throw new IllegalArgumentException("Geometria descontínua");last=end;
   double off=Math.min(dist(pts.get(b),target),dist(pts.get(end),target));
   if(Boolean.TRUE.equals(e.get("toll"))&&!dutra(e.get("names"))&&off>500)throw new IllegalArgumentException("Trecho tarifado não identificado");
   if(dutra(e.get("names"))&&off<500)nearDutra=true;
   if(!(e.get("end_node") instanceof Map<?,?> node)||!(node.get("elapsed_time") instanceof Number time))throw new IllegalArgumentException("Tempo por trecho indisponível");
   double seconds=time.doubleValue();if(!Double.isFinite(seconds)||seconds<previous)throw new IllegalArgumentException("Cronologia incompatível");previous=seconds;
   String type=String.valueOf(node.get("type"));
   if(type.equals("toll_booth")||type.equals("toll_gantry")){
    if(!type.equals("toll_booth")||dist(pts.get(end),target)>150||++booths!=1)throw new IllegalArgumentException("Outro pedágio ou travessia duplicada");
    boothIndex=end;elapsed=seconds;
   }
  }
  if(last!=pts.size()-1||booths!=1||!nearDutra||elapsed<0||Math.abs(previous-route.durationSeconds())>Math.max(120,route.durationSeconds()*.15))throw new IllegalArgumentException("Cobertura/tempo não confirmado: cabines="+booths+" tempo="+previous);
  int before=boothIndex,after=boothIndex;while(before>0&&dist(pts.get(before),pts.get(boothIndex))<120)before--;while(after<pts.size()-1&&dist(pts.get(after),pts.get(boothIndex))<120)after++;
  if(!matchesDirection(pts.get(before),pts.get(after),ida))throw new IllegalArgumentException("Sentido local incompatível");
  double distance=0;for(int j=1;j<=boothIndex;j++)distance+=dist(pts.get(j-1),pts.get(j));
  return new Leg(new Cartografo.Crossing(P6,direction,(int)Math.round(distance),Duration.ofMillis(Math.round(elapsed*1000))),PonteEvidencePilot.digest(trace));
 }
 private static LocalTime clockValue(String raw){
  var value=raw.strip();
  if(value.startsWith("~"))value=value.substring(1).strip();
  return LocalTime.parse(value);
 }
 private static LocalDateTime clock(Intake i,Nexus.Field f){return LocalDateTime.of(DAY,clockValue(i.value(f)));}
 public static boolean supports(Intake i){
  return i.value(Nexus.Field.DATE).equals(DAY.toString())&&i.value(Nexus.Field.CATEGORY).equals(CATEGORY)&&
   StatementGeography.phrase(i.value(Nexus.Field.ORIGIN),"Lorena")&&StatementGeography.phrase(i.value(Nexus.Field.DESTINATION),"São José dos Campos");
 }
 public static Proposal research(Intake i,NationalPlazaCatalog.Catalog catalog,LocalRoutingBridge.Engine trace,Transport fetch)throws Exception{
  if(!i.value(Nexus.Field.DOCUMENT).equals("Não tenho"))throw new IllegalArgumentException("Extrato original necessário");
  return research(i,new Extractor.Statement("",List.of(),List.of()),catalog,trace,fetch);
 }
 public static Proposal research(Intake i,Extractor.Statement statement,NationalPlazaCatalog.Catalog catalog,LocalRoutingBridge.Engine trace,Transport fetch)throws Exception{
  if(!supports(i)||!i.value(Nexus.Field.RETURN).equals("Dirigindo"))throw new IllegalArgumentException("Cenário fora da homologação");
  var a=i.chosenRouteHypothesis().orElseThrow();var b=i.chosenReturnHypothesis().orElseThrow();long rev=i.revision();
  if(dist(a.points().get(0),LORENA)>1000||dist(a.points().get(a.points().size()-1),SJC)>1000||dist(b.points().get(0),SJC)>1000||dist(b.points().get(b.points().size()-1),LORENA)>1000)throw new IllegalArgumentException("Extremos incompatíveis");
  var ida=leg(a,catalog,trace.route(traceRequest(a)),true);var volta=leg(b,catalog,trace.route(traceRequest(b)),false);
  var start=clock(i,Nexus.Field.DEPARTURE);var back=clock(i,Nexus.Field.RETURN_TIME);
  if(back.isBefore(start.plusSeconds((long)Math.ceil(a.durationSeconds()))))throw new IllegalArgumentException("Retorno incompatível");
  var ev=evidence(fetch.get(TABLE),fetch.get(GEO),fetch.get(NOTICE),fetch.get(OPERATOR),fetch.get(ACT));
  var rows=new ArrayList<ReportDocument.Passage>();var exactTimes=new ArrayList<LocalDateTime>();
  var audit=new StringBuilder("Corredor Moreira César; cobertura limitada. Modo: "+i.value(Nexus.Field.DOCUMENT)+"\n");
  for(var l:List.of(ida,volta)){
   var c=l.crossing();var base=l==ida?start:back;var time=base.plus(c.elapsed());
   exactTimes.add(time);
   var exactDate=time.toLocalDate();
   time=time.plusSeconds(150).withSecond(0).withNano(0).minusMinutes(time.plusSeconds(150).getMinute()%5);
   var dec=Pesquisador.validate(c,CATEGORY,exactDate,ev);
   if(dec.status()!=Pesquisador.Status.VALIDATED)throw new IllegalArgumentException(dec.reason());
   var gate=new ReportGate.Row("recon-"+c.direction(),new Association.Decision(Association.Status.COMPATIVEL,"Hipótese de rota escolhida; sem transação de extrato"),true,ReportGate.Provenance.RECONSTRUCTED,dec.cents());
   rows.add(new ReportDocument.Passage(gate,time,"BR-116 - Presidente Dutra","86,900","Moreira César (Pindamonhangaba/SP)",String.join("; ",dec.evidence().stream().map(Pesquisador.Evidence::url).collect(java.util.stream.Collectors.toList())),DAY,DAY.plusDays(1)));
   audit.append(c.direction()).append(" ").append(time).append(" centavos=").append(dec.cents()).append(" trace=").append(l.traceHash()).append('\n');
   for(var e:dec.evidence())audit.append(e.url()).append(" ").append(e.document()).append('\n');
  }
  if(i.revision()!=rev||!i.chosenRouteHypothesis().orElseThrow().equals(a)||!i.chosenReturnHypothesis().orElseThrow().equals(b))throw new IllegalArgumentException("Rota alterada");
  rows=new ArrayList<>(reconcile(i.value(Nexus.Field.DOCUMENT),ImportReview.plate(i.value(Nexus.Field.VEHICLE)),i.selectedPassages(),statement,rows,exactTimes));
  for(var c:i.selectedPassages())audit.append("Extrato id=").append(c.transaction().id()).append(" debitado=").append(c.transaction().debitCents()).append('\n');
  for(var row:rows)audit.append(row.gate().provenance()).append(" ").append(row.time()).append(" id=").append(row.gate().id()).append('\n');
  return new Proposal(i,a,b,rows,audit.toString());
 }
 /** A directional label is stronger than the estimated crossing clock; traffic may move the passage time. */
 private static int statementDirection(String description){
  boolean sul=description.contains("cesar_sul")||
      (description.contains("crescente")&&!description.contains("decrescente"));
  boolean norte=description.contains("cesar_norte")||description.contains("decrescente");
  return sul==norte?-1:(sul?0:1);
 }
 /** Match only inside the bounded test corridor/day. An unmatched same-day debit blocks emission. */
 static List<ReportDocument.Passage> reconcile(String mode,String plate,List<StatementReview.Candidate> picked,Extractor.Statement all,
   List<ReportDocument.Passage> inferred,List<LocalDateTime> exact){
  int count=switch(mode){case "Não tenho"->0;case "Parcial"->1;case "Completo"->2;default->-1;};
  if(inferred.size()!=2||exact.size()!=2||count<0||picked.size()!=count||!exact.stream().allMatch(t->t.toLocalDate().equals(DAY)))
   throw new IllegalArgumentException("Cobertura ou seleção insuficiente");
  var out=new ArrayList<>(inferred);
  var used=new HashSet<Integer>();var seen=new HashSet<String>();
  var pickedIds=picked.stream().map(v->v.transaction().id()).collect(java.util.stream.Collectors.toSet());
  if(pickedIds.size()!=count||!all.unresolvedLines().isEmpty())throw new IllegalArgumentException("Há registros de extrato não resolvidos");
  for(var t:all.transactions()){
   if(t.kind()==Extractor.Kind.NON_TOLL||!t.time().toLocalDate().equals(DAY))continue;
   if(!pickedIds.contains(t.id())||!seen.add(t.id()))throw new IllegalArgumentException("Passagem do dia não associada ou repetida; revise o extrato");
  }
  if(seen.size()!=count)throw new IllegalArgumentException("Seleção não corresponde ao extrato recebido");
  for(var candidate:picked){
   var t=candidate.transaction();String description=NationalPlazaCatalog.norm(t.description());
   if(all.transactions().stream().noneMatch(t::equals)||t.debitCents()<0||t.kind()!=Extractor.Kind.PASSAGE||
      candidate.decision().status()==Association.Status.INCOMPATIVEL||plate.length()!=7||!plate.equals(t.plate())||!description.contains("moreira_cesar"))
    throw new IllegalArgumentException("Identidade/placa da passagem não confirmada");
   var indices=new ArrayList<Integer>();
   int labeledDirection=statementDirection(description);
   if(labeledDirection>=0){
    // The label chooses the leg; the broad clock window still blocks unrelated passages.
    if(Math.abs(Duration.between(exact.get(labeledDirection),t.time()).toSeconds())<=PASSAGE_TIME_TOLERANCE_SECONDS)
     indices.add(labeledDirection);
   }else{
    for(int k=0;k<2;k++)
     if(Math.abs(Duration.between(exact.get(k),t.time()).toSeconds())<=PASSAGE_TIME_TOLERANCE_SECONDS)
      indices.add(k);
   }
   if(indices.size()!=1||!used.add(indices.get(0)))throw new IllegalArgumentException("Sentido ambíguo ou duplicado");
   int k=indices.get(0);
   // Where the statement carries a directional label, it must agree with the chosen leg.
   if((k==0&&(description.contains("decrescente")||description.contains("cesar_norte")))||
      (k==1&&(description.contains("crescente")&&!description.contains("decrescente")||description.contains("cesar_sul"))))
    throw new IllegalArgumentException("Sentido do extrato não coincide com a rota");
   var base=out.get(k);
   if(t.time().toLocalDate().isBefore(base.tariffFrom())||!t.time().toLocalDate().isBefore(base.tariffUntil()))
    throw new IllegalArgumentException("Data da passagem fora da vigência");
   out.set(k,new ReportDocument.Passage(new ReportGate.Row(t.id(),new Association.Decision(Association.Status.COMPATIVEL,"Extrato confirmado; placa, praça e sentido verificados; horário usado como apoio"),true,
    ReportGate.Provenance.EXTRACT_WITH_INFERRED_GEOGRAPHY,base.gate().officialCents()),
    t.time(),base.road(),base.km(),base.plaza(),base.source(),base.tariffFrom(),base.tariffUntil()));
  }
  return List.copyOf(out);
 }
 public static boolean confirm(Intake i,Proposal p,boolean confirmed,boolean online){
  if(!confirmed||!online||p==null||p.owner!=i||p.revision!=i.revision()||
      i.chosenRouteHypothesis().filter(p.outbound::equals).isEmpty()||i.chosenReturnHypothesis().filter(p.inbound::equals).isEmpty())return false;
  return i.value(Nexus.Field.DOCUMENT).equals("Não tenho")?i.acceptReconstruction(p.revision,p.rows):i.acceptReconciledRoundTrip(p.revision,p.rows);
 }
 public static String https(String url)throws IOException{
  if(!Set.of(TABLE,GEO,NOTICE,OPERATOR,ACT).contains(url))throw new IOException("Fonte não autorizada");
  var c=(javax.net.ssl.HttpsURLConnection)URI.create(url).toURL().openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setRequestProperty("User-Agent","PontoPedagio/0.0.68");
  try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode()+" "+url);try(var in=c.getInputStream();var out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;long start=System.nanoTime();while((n=in.read(b))!=-1){if(out.size()+n>2_000_000||System.nanoTime()-start>30_000_000_000L)throw new IOException("Limite da fonte");out.write(b,0,n);}String content=String.valueOf(c.getContentType()).toLowerCase(Locale.ROOT);return out.toString(content.contains("iso-8859-1")?StandardCharsets.ISO_8859_1.name():StandardCharsets.UTF_8.name());}}finally{c.disconnect();}
 }
}
