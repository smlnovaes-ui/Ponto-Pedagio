package br.com.pontopedagio.core;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Immutable data shared by preview and future Android PDF renderer. */
public final class ReportDocument {
 private ReportDocument(){}
 public record Header(String company, LocalDate date, String cia, String assistance,
   String accepted, String eta, String assistedVehicle, String assistedPlate,
   String travelVehicle, String travelPlate, String origin, String destination) {
  public Header { Objects.requireNonNull(date); for(String s:List.of(company,assistance,travelVehicle,origin,destination))
   if(s.isBlank())throw new IllegalArgumentException("Identificação incompleta"); }
 }
 public record Passage(ReportGate.Row gate, LocalDateTime time, String road, String km, String plaza,
   String source, LocalDate tariffFrom, LocalDate tariffUntil) {
  public Passage {
   Objects.requireNonNull(gate);Objects.requireNonNull(time);Objects.requireNonNull(tariffFrom);
   for(String s:List.of(road,km,plaza,source))if(s.isBlank())throw new IllegalArgumentException("Evidência incompleta");
   if(time.toLocalDate().isBefore(tariffFrom) || (tariffUntil!=null&&!time.toLocalDate().isBefore(tariffUntil)))
    throw new IllegalArgumentException("Tarifa fora de vigência");
   if(gate.provenance()==ReportGate.Provenance.RECONSTRUCTED && time.getMinute()%5!=0)
    throw new IllegalArgumentException("Horário reconstruído deve ser arredondado");
  }
 }
 public record Data(Header header,List<Passage> passages) {
  public Data { Objects.requireNonNull(header); passages=passages.stream().sorted(Comparator.comparing(Passage::time).thenComparing(x->x.gate().id())).collect(java.util.stream.Collectors.toUnmodifiableList()); }
  List<ReportGate.Row> gates(){return passages.stream().map(Passage::gate).collect(java.util.stream.Collectors.toUnmodifiableList());}
 }
 public static final class Preview {
  private final Data data; private final ReportGate.Preview gate;
  private Preview(Data data,ReportGate.Preview gate){this.data=data;this.gate=gate;}
  public Data data(){return data;} public long totalCents(){return gate.totalCents();}
 }
 public static Preview prepare(Nexus.Session session,Data data){return new Preview(data,ReportGate.prepare(session,data.gates()));}
 public static final class Approved {
  private final Preview preview; private final ReportGate.Approval approval;
  private Approved(Preview p,ReportGate.Approval a){preview=p;approval=a;}
  public boolean canIssue(Nexus.Session s,Data current){return preview.data.equals(current)&&approval.canIssue(s,current.gates());}
  public byte[] pdf(Nexus.Session s,Data current){
   if(!canIssue(s,current))throw new IllegalStateException("Relatório alterado; aprovar novamente");
   return PdfReport.render(preview);
  }
  public String html(Nexus.Session s,Data current){
   if(!canIssue(s,current))throw new IllegalStateException("Relatório alterado; aprovar novamente");
   return render(preview);
  }
 }
 public static Approved approve(Nexus.Session s,Preview p,Data current){
  if(!p.data.equals(current))throw new IllegalStateException("Dados alterados");
  return new Approved(p,ReportGate.approve(s,p.gate,current.gates()));
 }
 static String escape(String s){return s==null?"":s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
 static String money(long c){return String.format(Locale.forLanguageTag("pt-BR"),"R$ %,d,%02d",c/100,c%100);}
 private static String line(String label,String value){return value==null||value.isBlank()?"":"<div><b>"+label+":</b> "+escape(value)+"</div>";}
 private static final DateTimeFormatter DAY=DateTimeFormatter.ofPattern("dd/MM/uuuu"), CLOCK=DateTimeFormatter.ofPattern("HH:mm");
 private static void section(StringBuilder out,String title,List<Passage> rows){
  if(rows.isEmpty())return;
  if(!title.isEmpty())out.append("<h2>").append(title).append("</h2>");
  out.append("<table><thead><tr><th>Data</th><th>Hora</th><th>Rodovia</th><th>KM</th><th>Praça de pedágio</th><th>Tarifa integral (R$)</th></tr></thead><tbody>");
  for(Passage p:rows)out.append("<tr><td>").append(p.time.format(DAY)).append("</td><td>").append(p.time.format(CLOCK)).append("</td><td>").append(escape(p.road)).append("</td><td>").append(escape(p.km)).append("</td><td>").append(escape(p.plaza)).append("</td><td>").append(money(p.gate.officialCents())).append("</td></tr>");
  out.append("</tbody></table>");
 }
 public static String render(Preview p){
  Header h=p.data.header;
  StringBuilder out=new StringBuilder("<!doctype html><html lang='pt-BR'><meta charset='utf-8'><style>@page{size:A4;margin:15mm}body{font:10pt Helvetica,Arial,sans-serif;color:#222}h1{font-size:18pt;color:#17365D;margin-bottom:8px}h2{font-size:12pt;color:#17365D;margin-top:16px}table{width:100%;border-collapse:collapse;font-size:9pt}th{background:#17365D;color:white;text-align:left}td,th{padding:6px}tr:nth-child(even){background:#F2F4F7}td:last-child{text-align:right}thead{display:table-header-group}tr{break-inside:avoid}</style><h1>CONTROLE DE PEDÁGIOS</h1>");
  out.append("<div style='display:flex;justify-content:space-between;border-bottom:1px solid #17365D;padding-bottom:8px'><span>").append(escape(h.company)).append("</span><span>").append(h.date.format(DAY)).append("</span></div><h2>Dados do atendimento</h2>").append(line("CIA",h.cia)).append(line("Assistência",h.assistance)).append(line("Aceite/agendamento",h.accepted)).append(line("Prévia",h.eta)).append("<h2>Origem e destino</h2>").append(line("Origem",h.origin)).append(line("Destino",h.destination)).append("<h2>Identificação dos veículos</h2>").append(line("Veículo atendido",h.assistedVehicle+" | Placa: "+h.assistedPlate)).append(line("Veículo das passagens",h.travelVehicle+" | Placa: "+h.travelPlate));
  section(out,"",p.data.passages.stream().filter(x->x.gate.provenance()!=ReportGate.Provenance.RECONSTRUCTED).collect(java.util.stream.Collectors.toUnmodifiableList()));
  section(out,"Percurso reconstruído",p.data.passages.stream().filter(x->x.gate.provenance()==ReportGate.Provenance.RECONSTRUCTED).collect(java.util.stream.Collectors.toUnmodifiableList()));
  out.append("<div style='background:#F2F4F7;padding:10px;margin-top:10px;display:flex;justify-content:space-between;align-items:center'><b>Quantidade de passagens: ").append(p.data.passages.size()).append("</b><b style='color:#17365D;font-size:12pt'>Total: ").append(money(p.totalCents())).append("</b></div>");
  if(h.company().equals("QA Ponto Pedágio")){
  out.append("<h2>Fontes oficiais</h2>");
  p.data.passages.stream().flatMap(r->Arrays.stream(r.source().split("; "))).distinct().forEach(url->out.append("<div style='overflow-wrap:anywhere'>").append(escape(url)).append("</div>"));
  out.append("<p>QA - atendimento simulado; sem solicitação de reembolso.</p>");
  }
  out.append("</html>");
  return out.toString();
 }
}
