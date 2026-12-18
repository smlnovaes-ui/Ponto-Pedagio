package br.com.pontopedagio.core;

import java.math.*;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** BR-116 metropolitan express lanes. The ANTT table prices complete charging segments. */
public final class OfficialDutraFreeFlow {
 private OfficialDutraFreeFlow() {}
 public static final String SOURCE="https://anttlegis.antt.gov.br/action/ActionDatalegis.php?acao=abrirTextoAto&cod_menu=7795&cod_modulo=161&link=S&numeroAto=00000298&orgao=DG%2FANTT%2FMT&seqAto=000&tipo=DLB&valorAno=2026";
 public static final String GEOMETRY_SOURCE="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ccr-rio-sp/revisoes-e-reajustes/2026/sei_45291002_nota_tecnica_9210.pdf";
 public static final LocalDate EFFECTIVE=LocalDate.of(2026,10,23);
 public enum DayType { UTIL, SABADO, DOMINGO, IDA_FERIADO, EMENDA, VOLTA_FERIADO }
 public enum Segment {
  SP1(211760,215500), SP2(215500,228710), SP3(228710,231270),
  RJ1(231285,224800), RJ2(224800,218100), RJ3(218100,208960), RJ4(208960,208050);
  public final int entry,exit;
  Segment(int entry,int exit){this.entry=entry;this.exit=exit;}
  public boolean increasing(){return exit>entry;}
  boolean contains(int km){return km>=Math.min(entry,exit)&&km<=Math.max(entry,exit);}
 }
 /** A full segment of the express lane explicitly confirmed by the user for this leg. */
 public record Traversal(Segment segment,LocalDateTime enteredAt,DayType dayType,boolean expressConfirmed,
                         int entryMeters,int exitMeters) {
  public Traversal(Segment segment,LocalDateTime enteredAt,DayType dayType,boolean expressConfirmed){
   this(segment,enteredAt,dayType,expressConfirmed,segment.entry,segment.exit);
  }
  public Traversal { Objects.requireNonNull(segment); Objects.requireNonNull(enteredAt); Objects.requireNonNull(dayType); }
  public boolean full(){return entryMeters==segment.entry&&exitMeters==segment.exit;}
  public boolean valid(){return segment.contains(entryMeters)&&segment.contains(exitMeters)&&
   (segment.increasing()?exitMeters>entryMeters:exitMeters<entryMeters);}
 }
 public record Charge(Traversal traversal,BigDecimal amount,boolean confirmed) {}
 public record Result(List<Charge> charges,List<String> blockers) {
  public Result { charges=List.copyOf(charges); blockers=List.copyOf(blockers); }
  public BigDecimal total(){return charges.stream().filter(Charge::confirmed).map(Charge::amount).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,RoundingMode.HALF_UP);}
 }
 private static final Map<String,List<BigDecimal>> TABLE=table();
 private static Map<String,List<BigDecimal>> table(){
  var out=new HashMap<String,List<BigDecimal>>();
  for(String line:DutraFlowTariffData.TABLE.strip().split("\\R")){
   String[] f=line.split(" ");var prices=new ArrayList<BigDecimal>();
   for(int i=2;i<f.length;i++)prices.add(new BigDecimal(f[i].split(":")[1]));
   if(prices.size()!=6||out.put(f[0]+":"+f[1],List.copyOf(prices))!=null)throw new IllegalStateException("Tabela inválida");
  }
  if(out.size()!=168)throw new IllegalStateException("Tabela incompleta");
  return Map.copyOf(out);
 }
 public static boolean validDay(LocalDate date,DayType type){
  return switch(type){
   case UTIL -> date.getDayOfWeek()!=DayOfWeek.SATURDAY&&date.getDayOfWeek()!=DayOfWeek.SUNDAY;
   case SABADO -> date.getDayOfWeek()==DayOfWeek.SATURDAY;
   case DOMINGO -> date.getDayOfWeek()==DayOfWeek.SUNDAY;
   // The holiday schedule must be confirmed explicitly.
   case IDA_FERIADO, EMENDA, VOLTA_FERIADO -> true;
  };
 }
 public static Optional<BigDecimal> publishedPrice(Segment segment,LocalDateTime time,DayType type){
  if(segment==null||time==null||type==null||time.toLocalDate().isBefore(EFFECTIVE)||!validDay(time.toLocalDate(),type))return Optional.empty();
  var price=TABLE.get(segment.name()+":"+time.getHour()).get(type.ordinal());
  // The published RJ4 21h weekday cell has eight decimal places. Keep it pending.
  return price.scale()>6?Optional.empty():Optional.of(price);
 }
 public static Result calculate(OpenRouting.Geometry geometry,List<Traversal> traversals){
  return calculate(geometry,traversals,null);
 }
 public static Result calculate(OpenRouting.Geometry geometry,List<Traversal> traversals,LocalDateTime departure){
  var charges=new ArrayList<Charge>();var blockers=new ArrayList<String>();
  var seen=EnumSet.noneOf(Segment.class);
  // A broad geographic check rejects unrelated BR-116 routes. Exact lane and access
  // evidence still comes from the explicit confirmation for each segment.
  boolean metro=geometry.steps().stream().filter(s->s.roads().contains("BR-116"))
   .flatMap(s->s.geometry().stream()).anyMatch(p->p.lat()>=-23.9&&p.lat()<=-23.1&&p.lon()>=-46.9&&p.lon()<=-45.9);
  if(!traversals.isEmpty()&&!metro)return new Result(List.of(),List.of("A rota não confirma a BR-116 metropolitana."));
  Traversal previous=null;
  for(var t:traversals){
   if(departure!=null&&t.enteredAt().isBefore(departure)){
    blockers.add("Horário anterior à saída: "+t.segment());continue;
   }
   if(previous!=null&&(previous.segment().increasing()!=t.segment().increasing()||
      t.enteredAt().isBefore(previous.enteredAt())||
      (t.segment().increasing()?t.entryMeters()<previous.exitMeters():t.entryMeters()>previous.exitMeters()))){
    blockers.add("Ordem ou sentido dos trechos incompatível: "+t.segment());continue;
   }
   previous=t;
   if(!seen.add(t.segment())){blockers.add("Trecho repetido: "+t.segment());continue;}
   if(!t.expressConfirmed()){blockers.add("Pista expressa não confirmada: "+t.segment());continue;}
   var price=publishedPrice(t.segment(),t.enteredAt(),t.dayType());
   if(price.isEmpty()){blockers.add("Tarifa ou calendário pendente: "+t.segment());continue;}
   if(!t.valid()){blockers.add("Entrada ou saída fora do segmento: "+t.segment());continue;}
   if(t.full())charges.add(new Charge(t,price.get(),true));
   else {
    // The annex gives a full-segment amount. Published kilometre limits are rounded,
    // so a proportional value is only an estimate until the exact access is verified.
    var fraction=BigDecimal.valueOf(Math.abs(t.exitMeters()-t.entryMeters()))
     .divide(BigDecimal.valueOf(Math.abs(t.segment().exit-t.segment().entry)),MathContext.DECIMAL128);
    charges.add(new Charge(t,price.get().multiply(fraction),false));
    blockers.add("Trecho parcial exige conferência dos acessos: "+t.segment());
   }
  }
  return new Result(charges,blockers);
 }
 public static boolean metroPortal(NationalTollCatalog.Toll toll){
  return toll.road().equals("BR-116")&&toll.uf().equals("SP")&&toll.kmMeters()>=206000&&toll.kmMeters()<=231300&&
   Set.of("riosp","motiva_riosp").contains(NationalPlazaCatalog.norm(toll.concession()));
 }
 /** Only replace a portal lead when the confirmed segment covers its km and direction. */
 public static boolean covered(NationalTollCatalog.Toll toll,Result result){
  if(!metroPortal(toll))return false;
  String direction=NationalPlazaCatalog.norm(toll.direction());
  return result.charges().stream().filter(Charge::confirmed).anyMatch(c->c.traversal().segment().contains(toll.kmMeters())&&
   direction.equals(c.traversal().segment().increasing()?"crescente":"decrescente"));
 }
 /** Compare the official table with the reviewed snapshot. Any changed or missing cell requires review. */
 public static boolean matchesOfficialAct(String html){
  if(html==null||html.length()>4_000_000||!html.contains("00000298")||!html.contains("2026"))return false;
  var rows=Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>").matcher(html);
  var found=new HashMap<String,String>();
  try{
   while(rows.find()){
    var cells=Pattern.compile("(?is)<t[dh]\\b[^>]*>(.*?)</t[dh]>").matcher(rows.group(1));
    var fields=new ArrayList<String>();
    while(cells.find())fields.add(HtmlEntities.decode(cells.group(1).replaceAll("(?s)<[^>]*>","")).strip().replaceAll("\\s+"," "));
    if(fields.isEmpty()||!fields.get(0).matches("SP[123]|RJ[1234]"))continue;
    if(fields.size()!=15||!fields.get(1).matches("[0-9]{1,2}"))return false;
    var values=new ArrayList<String>();
    for(int i=3;i<15;i+=2){
     var price=Pattern.compile("R\\$\\s*(\\d+,\\d{6,8})").matcher(fields.get(i+1));
     if(!fields.get(i).matches("[0-9]+")||!price.matches())return false;
     values.add(fields.get(i)+":"+price.group(1).replace(',','.'));
    }
    if(found.put(fields.get(0)+":"+Integer.parseInt(fields.get(1)),String.join(" ",values))!=null)return false;
   }
   if(found.size()!=168)return false;
   for(String line:DutraFlowTariffData.TABLE.strip().split("\\R")){
    String[] f=line.split(" ",3);
    if(!f[2].equals(found.get(f[0]+":"+f[1])))return false;
   }
   return true;
  }catch(RuntimeException ex){return false;}
 }
}
