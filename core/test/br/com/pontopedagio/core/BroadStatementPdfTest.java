package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
import java.nio.file.*;
import static br.com.pontopedagio.core.Cartografo.*;
import static br.com.pontopedagio.core.Pesquisador.*;
/** Synthetic fixture only; deliberately not representing real tariffs or official evidence. */
public class BroadStatementPdfTest {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  var i=new Intake();
  i.answer(Nexus.Field.APPOINTMENT,"Empresa: Teste QA\nCIA: 2\nAss: QA-2026\nData: 28/11/2026\nAceite: 20:00\nVeículo: Fit\nPlaca: XYZ\nOrigem: Local A\nDestino: Local B");
  i.answer(Nexus.Field.REVIEW,"Confirmar dados");i.answer(Nexus.Field.DOCUMENT,"Completo");
  i.answer(Nexus.Field.VEHICLE,"Carro ABC1D23");i.answer(Nexus.Field.CATEGORY,"Passeio (2 eixos)");
  var text=String.join("\n",
   "27/11/2026 09:00 CARRO ABC1D23 PEDAGIO OUTRA 9,00",
   "28/11/2026 21:00 CARRO ABC1D23 PEDAGIO ALFA 0,57",
   "28/11/2026 21:30 CARRO XYZ9A99 PEDAGIO OUTRA 9,00",
   "28/11/2026 22:00 CARRO ABC1D23 ESTACIONAMENTO 20,00",
   "29/11/2026 00:20 CARRO ABC1D23 PEDAGIO ALFA 0,57",
   "30/11/2026 08:00 CARRO ABC1D23 PEDAGIO OUTRA 9,00");
  var stmt=ImportReview.parse(text);ok(stmt.transactions().size()==6);
  i.tripEnd(LocalDate.of(2026,11,29));
  var review=ImportReview.review(stmt,i.appointmentKey(),i.value(Nexus.Field.VEHICLE),LocalDate.of(2026,11,28),i.tripEnd(),Map.of());
  var ids=new LinkedHashSet<String>();for(var c:review.candidates()){if(c.decision().status()!=Association.Status.INCOMPATIVEL)ids.add(c.transaction().id());}
  ok(ids.size()==2);i.confirmImport(stmt,ids,Set.of());ok(i.selectedPassages().size()==2);
  var plaza=new Plaza("qa","Alfa","BR-000","SP","Cidade fictícia",1000,"Concessão fictícia",Kind.FREE_FLOW,Charge.BOTH,"fixture");
  var points=List.of(new SequentialAssociation.Point(plaza,Direction.CRESCENTE,null,null),new SequentialAssociation.Point(plaza,Direction.DECRESCENTE,null,null));
  var opt=new OperationalResearch.RouteOption(new SequentialAssociation.Route("fixture",points),"geometria sintética",Map.of(0,"A",1,"B"),true);
  var ev=new ArrayList<Evidence>();
  for(var authority:Authority.values())for(int j=0;j<2;j++)ev.add(new Evidence("qa",plaza.concession(),"Passeio (2 eixos)",points.get(j).direction(),LocalDate.of(2026,11,28+j),LocalDate.of(2026,11,29+j),60,authority,"https://"+authority.name().toLowerCase()+".example","fixture",true,true,j==0?"A":"B"));
  var outcome=OperationalResearch.investigate(i,List.of(opt),ev);
  ok(outcome.candidates().size()==1);var candidate=outcome.candidates().get(0);
  ok(!OperationalResearch.confirm(i,outcome,candidate,ev.subList(0,2),true,true,true));
  // A failed validation invalidates the previous revision; investigate again.
  outcome=OperationalResearch.investigate(i,List.of(opt),ev);candidate=outcome.candidates().get(0);
  ok(OperationalResearch.confirm(i,outcome,candidate,ev,true,true,true));
  var preview=i.reportPreview();ok(preview.totalCents()==120);ok(i.acceptedAudit().orElseThrow().debitCents()==114);ok(preview.data().passages().size()==2);
  var pdf=i.reportPdf(i.approveReport(preview));ok(new String(pdf,0,8,java.nio.charset.StandardCharsets.US_ASCII).startsWith("%PDF"));
  if(args.length>0)Files.write(Path.of(args[0]),pdf);
  System.out.println("Extrato abrangente sintético: 6 registros, 2 associados, R$ 1,14 debitado / R$ 1,20 integral; PDF aprovado.");
 }
}
