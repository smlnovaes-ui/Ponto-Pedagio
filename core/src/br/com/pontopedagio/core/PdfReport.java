package br.com.pontopedagio.core;
import java.io.*;
import java.nio.charset.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
/** Compact A4 PDF using standard PDF fonts; no Android or network dependency. */
final class PdfReport {
 private static final Charset WIN=Charset.forName("windows-1252");
 private static final String NAVY=".09 .21 .36",GRAY=".95 .96 .97",BLACK=".13 .13 .13";
 private static final int LEFT=43,RIGHT=552;
 private final List<String> pages=new ArrayList<>();private StringBuilder page;private int y;
 private static String number(double v){return String.format(Locale.ROOT,"%.2f",v);}
 private static String hex(String s){if(!WIN.newEncoder().canEncode(s))throw new IllegalArgumentException("Caractere não suportado no PDF");var out=new StringBuilder();for(byte b:s.getBytes(WIN))out.append(String.format(Locale.ROOT,"%02X",b&255));return out.toString();}
 private void text(String s,int x,int y,int size,boolean bold,String color){page.append("BT /").append(bold?"F2":"F1").append(' ').append(size).append(" Tf ").append(color).append(" rg 1 0 0 1 ").append(x).append(' ').append(y).append(" Tm <").append(hex(s)).append("> Tj ET\n");}
 private void box(int x,int y,int w,int h,String color){page.append(color).append(" rg ").append(x).append(' ').append(y).append(' ').append(w).append(' ').append(h).append(" re f\n");}
 private void newPage(){if(page!=null)finishPage();page=new StringBuilder();y=785;text("CONTROLE DE PEDÁGIOS",LEFT,y,18,true,NAVY);y-=25;}
 private void finishPage(){text("Página "+(pages.size()+1),LEFT,43,9,false,BLACK);pages.add(page.toString());}
 private void space(int h){if(y-h<65)newPage();}
 private static List<String> wrap(String s,int max){var lines=new ArrayList<String>();String rest=s.replaceAll("\\s+"," ").strip();while(rest.length()>max){int p=rest.lastIndexOf(' ',max);if(p<=0)p=max;lines.add(rest.substring(0,p));rest=rest.substring(p).strip();}lines.add(rest);return lines;}
 private void field(String label,String value){if(value==null||value.isBlank())return;for(String line:wrap(label+": "+value,85)){space(15);text(line,LEFT,y,10,false,BLACK);y-=14;}}
 private void section(String s){space(32);y-=7;text(s,LEFT,y,11,true,NAVY);y-=15;}
 private void tableHead(){space(30);box(LEFT,y-7,RIGHT-LEFT,23,NAVY);String[] labels={"Data","Hora","Rodovia","KM","Praça de pedágio","Tarifa integral (R$)"};int[] x={48,110,151,263,320,469};for(int j=0;j<x.length;j++)text(labels[j],x[j],y+1,9,true,"1 1 1");y-=20;}
 private void table(String title,List<ReportDocument.Passage> rows){if(rows.isEmpty())return;space(60);if(!title.isEmpty())section(title);tableHead();int index=0;
  for(var p:rows){var road=wrap(p.road(),19);var plaza=wrap(p.plaza(),25);int h=Math.max(road.size(),plaza.size())*12+9;if(h>650)throw new IllegalArgumentException("Descrição extensa");if(y-h<65){newPage();if(!title.isEmpty())section(title);tableHead();}
   if(index++%2==1)box(LEFT,y-h+6,RIGHT-LEFT,h,GRAY);
   text(p.time().format(DateTimeFormatter.ofPattern("dd/MM/uuuu")),48,y,9,false,BLACK);text(p.time().format(DateTimeFormatter.ofPattern("HH:mm")),110,y,9,false,BLACK);
   for(int j=0;j<road.size();j++)text(road.get(j),151,y-j*12,9,false,BLACK);text(p.km(),263,y,9,false,BLACK);
   for(int j=0;j<plaza.size();j++)text(plaza.get(j),320,y-j*12,9,false,BLACK);
   String money=ReportDocument.money(p.gate().officialCents()).replace("R$ ","");if(money.length()>12)throw new IllegalArgumentException("Tarifa extensa");text(money,547-money.length()*5,y,9,false,BLACK);y-=h;
  }
 }
 static byte[] render(ReportDocument.Preview preview){var r=new PdfReport();r.newPage();var h=preview.data().header();r.text(h.company(),LEFT,r.y,10,false,BLACK);r.text(h.date().format(DateTimeFormatter.ofPattern("dd/MM/uuuu")),RIGHT-51,r.y,10,false,BLACK);r.y-=10;r.box(LEFT,r.y,RIGHT-LEFT,1,NAVY);r.y-=15;
  r.section("Dados do atendimento");r.field("CIA",h.cia()+"    Assistência: "+h.assistance());r.field("Aceite/agendamento",h.accepted());r.field("Prévia",h.eta());
  r.section("Origem e destino");r.field("Origem",h.origin());r.field("Destino",h.destination());
  r.section("Identificação dos veículos");r.field("Veículo atendido",h.assistedVehicle()+" | Placa: "+h.assistedPlate());r.field("Veículo das passagens",h.travelVehicle()+" | Placa: "+h.travelPlate());r.y-=10;
  var rows=preview.data().passages();r.table("",rows.stream().filter(p->p.gate().provenance()!=ReportGate.Provenance.RECONSTRUCTED).collect(java.util.stream.Collectors.toList()));r.table("Percurso reconstruído",rows.stream().filter(p->p.gate().provenance()==ReportGate.Provenance.RECONSTRUCTED).collect(java.util.stream.Collectors.toList()));
  r.space(50);r.y-=10;r.box(LEFT,r.y-27,RIGHT-LEFT,39,GRAY);r.text("Quantidade de passagens: "+rows.size(),LEFT+8,r.y-5,10,true,BLACK);r.text("Total: "+ReportDocument.money(preview.totalCents()),RIGHT-103,r.y-5,12,true,NAVY);r.y-=49;
  if(h.company().equals("QA Ponto Pedágio")){
  r.section("Fontes oficiais");
   for(String source:rows.stream().flatMap(p->Arrays.stream(p.source().split("; "))).distinct().collect(java.util.stream.Collectors.toList()))r.field("Fonte",source);
  r.field("Finalidade","QA - atendimento simulado; sem solicitação de reembolso.");
  }
  r.finishPage();return r.encode();
 }
 private byte[] encode(){try{var objects=new ArrayList<String>();objects.add("<< /Type /Catalog /Pages 2 0 R >>");StringBuilder kids=new StringBuilder();for(int i=0;i<pages.size();i++)kids.append(5+i*2).append(" 0 R ");objects.add("<< /Type /Pages /Count "+pages.size()+" /Kids ["+kids+"] >>");objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>");objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>");for(int i=0;i<pages.size();i++){int stream=6+i*2;String data=pages.get(i);objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents "+stream+" 0 R >>");objects.add("<< /Length "+data.length()+" >>\nstream\n"+data+"endstream");}var out=new ByteArrayOutputStream();write(out,"%PDF-1.4\n");var offsets=new ArrayList<Integer>();for(int i=0;i<objects.size();i++){offsets.add(out.size());write(out,(i+1)+" 0 obj\n"+objects.get(i)+"\nendobj\n");}int xref=out.size();write(out,"xref\n0 "+(objects.size()+1)+"\n0000000000 65535 f \n");for(int n:offsets)write(out,String.format(Locale.ROOT,"%010d 00000 n \n",n));write(out,"trailer\n<< /Size "+(objects.size()+1)+" /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF\n");return out.toByteArray();}catch(IOException e){throw new IllegalStateException(e);}}
 private static void write(ByteArrayOutputStream out,String s)throws IOException{out.write(s.getBytes(StandardCharsets.US_ASCII));}
}
