package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
public class PonteEvidencePilotTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 // Synthetic markup, not archived source documents or a real trip.
 static final String REG="Atualizado em 03/12/2026<table><tr><th>Praça 1</th></tr><tr><td>1</td><td>Automóvel</td><td>2</td><td>Simples</td><td>1</td><td>6,90</td></tr></table>";
 static final String GEO="NITEROÍ-1 BR-101 RJ 322,23 Niterói Principal Decrescente -22,877944 -43,115734";
 static final String OP="zero hora de 2 de dezembro de 2026 Decisão SUROD nº 1988/2026 <table><tr><td>1</td><td>Automóvel, caminhonete e furgão</td><td>6,90</td></tr></table>";
 static final String HISTORY="DECISAO_SUROD_N__1.988__DE_23_DE_NOVEMBRO_DE_2026.pdf";
 static Intake intake(String desc){
  var i=new Intake();
  i.answer(Nexus.Field.APPOINTMENT,"Empresa: Teste QA\nCIA: 2\nAss: QA\nData: 03/12/2026\nAceite: 10:00\nVeículo: Fit\nPlaca: XYZ\nOrigem: Rio de Janeiro\nDestino: Niterói");
  i.answer(Nexus.Field.REVIEW,"Confirmar dados");i.answer(Nexus.Field.DOCUMENT,"Completo");i.answer(Nexus.Field.VEHICLE,"Carro ABC1D23");i.answer(Nexus.Field.CATEGORY,"Passeio (2 eixos)");
  var stmt=ImportReview.parse("03/12/2026 11:00 CARRO ABC1D23 PEDAGIO "+desc+" 6,55");
  ok(stmt.transactions().size()==1);i.tripEnd(LocalDate.of(2026,12,3));i.confirmImport(stmt,Set.of(stmt.transactions().get(0).id()),Set.of());return i;
 }
 public static void main(String[] args)throws Exception{
  var sources=Map.of(PonteEvidencePilot.REGULATOR,REG,PonteEvidencePilot.GEOGRAPHY,GEO,PonteEvidencePilot.OPERATOR,OP,PonteEvidencePilot.HISTORY,HISTORY);
  ok(PonteEvidencePilot.verify(REG,GEO,OP,HISTORY).size()==2);
  ok(PonteEvidencePilot.verify(REG.replace("Automóvel","Autom&oacute;vel").replace("Praça","Pra&ccedil;a"),GEO.replace("Í","&Iacute;"),OP.replace("º","&ordm;").replace("ã","&atilde;").replace("ó","&oacute;"),HISTORY).size()==2);
  ok(PonteEvidencePilot.diagnostic(REG,GEO,OP,HISTORY).equals("validado"));
  ok(!PonteEvidencePilot.diagnostic(REG,GEO,OP,"").equals("validado"));
  ok(PonteEvidencePilot.verify(REG.replace("6,90","6,80"),GEO,OP,HISTORY).isEmpty());
  ok(PonteEvidencePilot.verify(REG,GEO,OP.replace("2 de dezembro","4 de dezembro"),HISTORY).isEmpty());
  ok(PonteEvidencePilot.verify(REG,GEO.replace("Decrescente","Crescente"),OP,HISTORY).isEmpty());
  ok(PonteEvidencePilot.verify(REG,GEO,OP,"sem ato").isEmpty());
  var i=intake("NITEROI BR-101/RJ KM 322,230");
  ok(PonteEvidencePilot.supports(i));
  var p=PonteEvidencePilot.research(i,sources::get).orElseThrow();
  ok(p.cents()==690);ok(!PonteEvidencePilot.confirm(i,p,false,true));ok(!PonteEvidencePilot.confirm(i,p,true,false));
  var other=intake("NITEROI BR-101/RJ KM 322,230");ok(!PonteEvidencePilot.confirm(other,p,true,true));
  ok(!PonteEvidencePilot.supports(intake("NITEROI BR-101/RJ KM 322,200")));
  ok(PonteEvidencePilot.confirm(i,p,true,true));var preview=i.reportPreview();ok(preview.totalCents()==690);ok(i.acceptedAudit().orElseThrow().debitCents()==655);
  var pdf=i.reportPdf(i.approveReport(preview));ok(new String(pdf,0,4,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF"));
  ok(!PonteEvidencePilot.confirm(i,p,true,true));
  System.out.println("Ponte piloto (fixture): tarifa divergente, vigência, sentido, cobertura, revisão e PDF verificados.");
 }
}
