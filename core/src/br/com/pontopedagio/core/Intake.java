package br.com.pontopedagio.core;

import java.time.*;
import java.time.format.*;
import java.util.*;
import static br.com.pontopedagio.core.Nexus.*;

/** ATLAS interaction adapter. No answer here certifies a tariff or an actual transaction. */
public final class Intake {
 private final Session session=new Session();
 private final EnumMap<Field,Integer> responses=new EnumMap<>(Field.class);
 private int unknownResponses;
 private boolean pdfGenerated;
 public record Metrics(int responses,int distinctFields,int repeatedResponses,int unknownResponses,boolean auditReady,boolean pdfGenerated){}
 public Metrics metrics(){int n=responses.values().stream().mapToInt(Integer::intValue).sum();return new Metrics(n,responses.size(),n-responses.size(),unknownResponses,(acceptedAudit().isPresent()||reconstructionData().isPresent()),pdfGenerated);}
 public Intake(){session.requireIntakeDetails();}
 public Extractor.Appointment appointment(){return Extractor.appointment(value(Field.APPOINTMENT));}
 /** A day in a statement is only a suggestion, never proof of the attendance date. */
 public static Optional<String> dateSuggestion(Extractor.Statement statement){
  var days=statement.transactions().stream().filter(t->t.kind()==Extractor.Kind.PASSAGE).map(t->t.time().toLocalDate()).distinct().limit(2).collect(java.util.stream.Collectors.toList());
  return days.size()==1?Optional.of(days.get(0).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))):Optional.empty();
 }
 private final EnumMap<Field,String> values=new EnumMap<>(Field.class);
 private List<StatementReview.Candidate> selectedPassages=List.of();
 private LocalDate tripEnd;
 public void tripEnd(LocalDate day){if(day!=null&&day.isBefore(LocalDate.parse(value(Field.DATE))))throw new IllegalArgumentException("Retorno anterior ao atendimento");if(!Objects.equals(tripEnd,day)){tripEnd=day;reopenImport();}}
 public LocalDate tripEnd(){return tripEnd;}
 public List<StatementReview.Candidate> selectedPassages(){return selectedPassages;}
 public void confirmImport(Extractor.Statement statement,Set<String> ids,Set<String> confirmedKinds){
  try{confirmImport(statement,ids,confirmedKinds,null);}catch(java.io.IOException e){throw new IllegalStateException(e);}
 }
 public String appointmentKey(){return AssociationLedger.appointment(value(Field.COMPANY),value(Field.ASSISTANCE),LocalDate.parse(value(Field.DATE)));}
 public void confirmImport(Extractor.Statement statement,Set<String> ids,Set<String> confirmedKinds,AssociationLedger ledger)throws java.io.IOException{
  if(next().status()!=Status.PROCESS||!next().message().startsWith("Associar"))throw new IllegalStateException("Etapa de associação indisponível");
  LocalDate day=LocalDate.parse(value(Field.DATE));
  var review=ImportReview.review(statement,appointmentKey(),value(Field.VEHICLE),day,tripEnd,ledger==null?Map.of():ledger.assignments(statement));
  var confirmed=ImportReview.confirm(review,ids,confirmedKinds);
  if(ledger!=null)ledger.reserve(appointmentKey(),confirmed);
  selectedPassages=confirmed;
  session.associationCompleted();session.set(Field.ASSOCIATION,Fact.CONFIRMED);
 }
 public void reopenImport(){clearRecovery();selectedPassages=List.of();session.contentChanged(Field.DOCUMENT);}
 private ResearchRecovery.Cause recoveryCause;
 private String recoveryHint="";
 private boolean recoveryAnswered;
 /** Request is bound to this intake, not just a revision number shared by different drafts. */
 public static final class RouteRequest {
  private final Intake owner;private final long revision;private final long generation;private final String origin,destination;private final boolean driving;
  private RouteRequest(Intake owner,long revision,long generation){this.owner=owner;this.revision=revision;this.generation=generation;origin=owner.value(Field.ORIGIN);destination=owner.value(Field.DESTINATION);driving=owner.value(Field.RETURN).equals("Dirigindo");}
  public String origin(){return origin;} public String destination(){return destination;} public boolean returnsDriving(){return driving;}
  public long revision(){return revision;}
 }
 private long routeGeneration;
 private RouteWorkflow.Outcome routeOutcome,returnOutcome; private Integer returnChoice;
 private long routeOutcomeGeneration=-1;
 private Integer routeChoice;
 public RouteRequest beginRouteResearch(){
  if(value(Field.ORIGIN).isBlank()||value(Field.DESTINATION).isBlank())throw new IllegalStateException("Endereços pendentes");
  routeGeneration++;routeOutcome=null;returnOutcome=null;routeChoice=null;returnChoice=null;
  return new RouteRequest(this,session.revision(),routeGeneration);
 }
 public boolean acceptRouteResearch(RouteRequest request,RouteWorkflow.Outcome outcome){
  if(request==null||outcome==null||request.owner!=this||request.revision!=session.revision()||request.generation!=routeGeneration||outcome.revision()!=request.revision||outcome.status()==RouteWorkflow.Status.OBSOLETE)return false;
  if((outcome.status()==RouteWorkflow.Status.ROUTE_CANDIDATES)!=!outcome.alternatives().isEmpty()||outcome.alternatives().size()>10)return false;
  routeOutcome=outcome;returnOutcome=null;routeOutcomeGeneration=routeGeneration;routeChoice=null;returnChoice=null;return true;
 }
 public Optional<RouteWorkflow.Outcome> routeResearch(){
  return routeOutcome!=null&&routeOutcome.revision()==session.revision()&&routeOutcomeGeneration==routeGeneration?Optional.of(routeOutcome):Optional.empty();
 }
 public boolean acceptRoundTrip(RouteRequest request,RouteWorkflow.RoundTrip result){
  if(request==null||result==null||result.inbound()==null)return false;
  var back=result.inbound();if(back.revision()!=request.revision||back.status()==RouteWorkflow.Status.OBSOLETE||back.alternatives().size()>10||(back.status()==RouteWorkflow.Status.ROUTE_CANDIDATES)!=!back.alternatives().isEmpty()||!request.driving&&!back.alternatives().isEmpty())return false;
  if(!acceptRouteResearch(request,result.outbound()))return false;
  returnOutcome=back;return true;
 }
 public Optional<RouteWorkflow.Outcome> returnResearch(){return routeResearch().isPresent()?Optional.ofNullable(returnOutcome):Optional.empty();}
 public void chooseReturnHypothesis(int index){var result=returnResearch().orElseThrow(()->new IllegalStateException("Pesquisa de retorno ausente"));if(result.status()!=RouteWorkflow.Status.ROUTE_CANDIDATES||index<0||index>=result.alternatives().size())throw new IllegalArgumentException("Hipótese inválida");returnChoice=index;}
 public Optional<OpenRouting.Geometry> chosenReturnHypothesis(){return returnChoice==null?Optional.empty():returnResearch().map(r->r.alternatives().get(returnChoice));}
 /** Driver selection means a hypothesis to investigate, not confirmation of geography or tariffs. */
 public void chooseRouteHypothesis(int index){
  var result=routeResearch().orElseThrow(()->new IllegalStateException("Pesquisa ausente ou obsoleta"));
  if(result.status()!=RouteWorkflow.Status.ROUTE_CANDIDATES||index<0||index>=result.alternatives().size())throw new IllegalArgumentException("Hipótese inválida");
  routeChoice=index;
 }
 public Optional<OpenRouting.Geometry> chosenRouteHypothesis(){
  return routeChoice==null?Optional.empty():routeResearch().map(r->r.alternatives().get(routeChoice));
 }
 public long revision(){return session.revision();}
 public boolean researchFailed(long revision,ResearchRecovery.Cause cause){if(revision!=session.revision())return false;recoveryCause=Objects.requireNonNull(cause);session.set(Field.TARIFF,Fact.MISSING);return true;}
 public Optional<ResearchRecovery.Advice> recovery(){return recoveryCause==null?Optional.empty():Optional.of(ResearchRecovery.advise(recoveryCause,recoveryAnswered||session.fact(Field.ROUTE)!=Fact.MISSING, !value(Field.DOCUMENT).equals("Não tenho")));}
 public String recoveryHint(){return recoveryHint;}
 public boolean recoveryAnswered(){return recoveryAnswered;}
 public void restoreRecovery(ResearchRecovery.Cause cause,String hint,boolean answered){recoveryCause=Objects.requireNonNull(cause);recoveryHint=Objects.requireNonNull(hint);recoveryAnswered=answered;session.set(Field.TARIFF,Fact.MISSING);}
 public void recoveryRoute(String hint){if(recoveryCause!=ResearchRecovery.Cause.ROUTE||recoveryAnswered||session.fact(Field.ROUTE)!=Fact.MISSING)throw new IllegalStateException("Pergunta indisponível");recoveryHint=Objects.requireNonNull(hint).strip();recoveryAnswered=true;session.set(Field.GEOGRAPHY,Fact.UNKNOWN);session.set(Field.TARIFF,Fact.MISSING);}
 public void clearRecovery(){recoveryCause=null;recoveryHint="";recoveryAnswered=false;}
 /** A newly received document replaces the no-document mode; association must be repeated. */
 public void supplementDocument(String kind){
  Document d=switch(kind){case "Completo"->Document.COMPLETE;case "Parcial"->Document.PARTIAL;default->throw new IllegalArgumentException("Documento inválido");};
  String previous=value(Field.DOCUMENT);
  if(previous.equals("Não tenho")||previous.equals("Parcial")&&d==Document.COMPLETE){values.put(Field.DOCUMENT,kind);session.document(d);session.needsReconstruction(false,false,false);}
  clearRecovery();reopenImport();
 }
 private ReportDocument.Data reconstructed;
 private long reconstructionRevision=-1;
 public Optional<ReportDocument.Data> reconstructionData(){return reconstructionRevision==session.revision()?Optional.ofNullable(reconstructed):Optional.empty();}
 /** Separate provenance: no statement transaction, debit or fake receipt is created. */
 boolean acceptReconstruction(long expectedRevision, List<ReportDocument.Passage> passages){
  if(expectedRevision!=session.revision()||!value(Field.DOCUMENT).equals("Não tenho")||!selectedPassages.isEmpty()||next().status()!=Status.PROCESS||!next().message().startsWith("Associar")||passages.isEmpty())return false;
  var ids=new HashSet<String>();
  for(var p:passages)if(p.gate().provenance()!=ReportGate.Provenance.RECONSTRUCTED||!p.gate().confirmed()||p.gate().officialCents()==null||p.gate().officialCents()<0||!ids.add(p.gate().id()))return false;
  var data=new ReportDocument.Data(Editor.header(this),passages);
  session.associationCompleted();session.set(Field.ASSOCIATION,Fact.CONFIRMED);
  session.researchCompleted();session.set(Field.GEOGRAPHY,Fact.CONFIRMED);session.set(Field.TARIFF,Fact.CONFIRMED);
  reconstructed=data;reconstructionRevision=session.revision();return true;
 }
 /** Accept a corridor proposal only when every selected statement row is preserved once. */
 boolean acceptReconciledRoundTrip(long expectedRevision,List<ReportDocument.Passage> passages){
  String mode=value(Field.DOCUMENT);
  int count=mode.equals("Parcial")?1:mode.equals("Completo")?2:-1;
  if(expectedRevision!=session.revision()||count<0||selectedPassages.size()!=count||passages.size()!=2||
     session.fact(Field.ASSOCIATION)!=Fact.CONFIRMED)return false;
  var ids=new HashSet<String>();int rebuilt=0;
  for(var row:passages){
   var g=row.gate();
   if(!g.confirmed()||g.officialCents()==null||g.officialCents()<0||g.decision().status()==Association.Status.INCOMPATIVEL)return false;
   if(g.provenance()==ReportGate.Provenance.RECONSTRUCTED){if(!g.id().startsWith("recon-")||++rebuilt>1)return false;}
   else if(g.provenance()!=ReportGate.Provenance.EXTRACT_WITH_INFERRED_GEOGRAPHY||!ids.add(g.id())||
     selectedPassages.stream().noneMatch(c->c.transaction().id().equals(g.id())&&c.transaction().time().equals(row.time())))return false;
  }
  if(ids.size()!=count||rebuilt!=2-count)return false;
  var data=new ReportDocument.Data(Editor.header(this),passages);
  clearRecovery();session.researchCompleted();session.set(Field.GEOGRAPHY,Fact.CONFIRMED);session.set(Field.TARIFF,Fact.CONFIRMED);
  reconstructed=data;reconstructionRevision=session.revision();return true;
 }
 private StatementAudit.Result acceptedAudit;
 private long auditRevision=-1;
 public Optional<StatementAudit.Result> acceptedAudit(){return auditRevision==session.revision()?Optional.ofNullable(acceptedAudit):Optional.empty();}
 /** Trusted specialist adapter only; UI answers cannot certify research. */
 public StatementAudit.Result audit(Map<String,StatementAudit.Geography> geography,List<Pesquisador.Evidence> evidence,boolean coverageReviewed){
  return StatementAudit.evaluate(selectedPassages,geography,evidence,value(Field.CATEGORY),coverageReviewed);
 }
 public boolean acceptAudit(long expectedRevision,Map<String,StatementAudit.Geography> geography,List<Pesquisador.Evidence> evidence,boolean coverageReviewed){
  if(expectedRevision!=session.revision()||session.fact(Field.ASSOCIATION)!=Fact.CONFIRMED||MoreiraRoundTrip.supports(this))return false;
  var result=audit(geography,evidence,coverageReviewed);
  if(!result.ready()||!SpecialistLoops.argos(selectedPassages,result)){acceptedAudit=null;auditRevision=-1;session.set(Field.TARIFF,Fact.MISSING);return false;}
  clearRecovery();session.researchCompleted();session.set(Field.GEOGRAPHY,Fact.CONFIRMED);session.set(Field.TARIFF,Fact.CONFIRMED);acceptedAudit=result;auditRevision=session.revision();return true;
 }
 public ReportDocument.Preview reportPreview(){
  if(reconstructionData().isPresent())return ReportDocument.prepare(session,reconstructionData().orElseThrow());
  var audit=acceptedAudit().orElseThrow(()->new IllegalStateException("Auditoria pendente"));
  var data=Editor.data(this,audit);if(QualityEvaluator.editor(this,audit,data)!=SpecialistKnowledge.Verdict.VERIFIED)throw new IllegalStateException("Fidelidade do relatório não confirmada");
  return ReportDocument.prepare(session,data);
 }
 public ReportDocument.Approved approveReport(ReportDocument.Preview preview){
  if(reconstructionData().isPresent())return ReportDocument.approve(session,preview,reconstructionData().orElseThrow());
  var audit=acceptedAudit().orElseThrow(()->new IllegalStateException("Auditoria pendente"));
  return ReportDocument.approve(session,preview,Editor.data(this,audit));
 }
 public byte[] reportPdf(ReportDocument.Approved approval){
  if(reconstructionData().isPresent()){byte[] pdf=approval.pdf(session,reconstructionData().orElseThrow());pdfGenerated=true;return pdf;}
  var audit=acceptedAudit().orElseThrow(()->new IllegalStateException("Auditoria pendente"));
  byte[] pdf=approval.pdf(session,Editor.data(this,audit));pdfGenerated=true;return pdf;
 }
 /** Estimated departure, not evidence of actual travel. Preserves midnight rollover. */
 public Optional<LocalDateTime> estimatedDeparture(){
  if(value(Field.DATE).isBlank())return Optional.empty();
  var a=appointment();var accepted=a.field(Extractor.Field.ACCEPTED);
  var clock=accepted.value();
  if(accepted.status()==Extractor.Status.MISSING){
   var header=a.field(Extractor.Field.SCHEDULED);
   // Only the explicitly recognized PIER date/time line is an activation proxy.
   if(header.evidence().size()==1 && header.evidence().get(0).original().strip().matches("[0-9]{2}/[0-9]{2} [0-9]{2}:[0-9]{2}")){
    var day=LocalDate.parse(value(Field.DATE));
    if(header.evidence().get(0).original().strip().startsWith(day.format(DateTimeFormatter.ofPattern("dd/MM"))))clock=header.value();
   }
  }
  var eta=a.field(Extractor.Field.ETA).value();
  if(clock.isEmpty()||eta.isEmpty())return Optional.empty();
  var m=java.util.regex.Pattern.compile("(?iu)^([0-9]{1,4})\\s*(?:min\\.?|minuto(?:s)?)$").matcher(eta.get());
  if(!m.matches())return Optional.empty();
  int minutes=Integer.parseInt(m.group(1));if(minutes>1440)return Optional.empty();
  return Optional.of(LocalDateTime.of(LocalDate.parse(value(Field.DATE)),LocalTime.parse(clock.get())).plusMinutes(minutes));
 }
 public Next next(){
  if(MoreiraRoundTrip.supports(this))session.needsReconstruction(true,true,true);
  Next n=Nexus.next(session);
  if(n.question()!=null&&n.question().field()==Field.DEPARTURE){
   estimatedDeparture().ifPresent(dt->put(Field.DEPARTURE,"~"+dt.format(DateTimeFormatter.ofPattern("HH:mm")),Fact.CONFIRMED));
   n=Nexus.next(session);
  }
  if(n.question()!=null&&n.question().field()==Field.STAY){
   put(Field.STAY,"~30",Fact.CONFIRMED);
   n=Nexus.next(session);
  }
  return n;
 }
 public boolean estimatedStay(){return value(Field.STAY).startsWith("~");}
 public Map<Field,String> answers(){return Map.copyOf(values);}
 public String value(Field f){return values.getOrDefault(f,"");}
 private void require(Field f){if(f==Field.STAY && estimatedStay())return;Next n=(f==Field.DEPARTURE||f==Field.STAY)?Nexus.next(session):next();if(n.question()==null||n.question().field()!=f)throw new IllegalStateException("Pergunta desatualizada");}
 private void put(Field f,String answer,Fact fact){
  if(!Objects.equals(values.put(f,answer),answer)&&session.fact(f)==fact)session.contentChanged(f);
  session.set(f,fact);
 }
 public void answer(Field f,String raw){
  require(f);String v=Objects.requireNonNull(raw).strip();
  if(v.isEmpty())throw new IllegalArgumentException("Informe uma resposta.");
  switch(f){
   case APPOINTMENT -> put(f,raw,Fact.CONFIRMED);
   case REVIEW -> {
    if(!v.equals("Confirmar dados"))throw new IllegalArgumentException("Confirme ou corrija o chamado");
    var a=appointment();
    Map<Field,Extractor.Field> mapping=Map.of(Field.COMPANY,Extractor.Field.COMPANY,Field.ASSISTANCE,Extractor.Field.ASSISTANCE,Field.ORIGIN,Extractor.Field.ORIGIN,Field.DESTINATION,Extractor.Field.DESTINATION,Field.DATE,Extractor.Field.DATE);
    for(var entry:mapping.entrySet()){
     var c=a.field(entry.getValue());
     if(c.value().isPresent()){
      String val=c.value().orElseThrow();if(entry.getKey()==Field.DATE)val=LocalDate.parse(val,DateTimeFormatter.ofPattern("dd/MM/uuuu")).toString();
      put(entry.getKey(),val,Fact.CONFIRMED);
     }else if(c.status()==Extractor.Status.CONFLICT||c.status()==Extractor.Status.INVALID)session.set(entry.getKey(),Fact.CONFLICT);
    }
    put(f,v,Fact.CONFIRMED);
    session.set(Field.POLICY,Fact.CONFIRMED);
   }
   case COMPANY,ASSISTANCE,ORIGIN,DESTINATION -> put(f,v,Fact.CONFIRMED);
   case CATEGORY -> {if(!List.of("Passeio (2 eixos)","Moto","Utilitário","Caminhão / ônibus").contains(v))throw new IllegalArgumentException("Categoria inválida");put(f,v,Fact.CONFIRMED);}

   case DATE -> {LocalDate d=v.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")?LocalDate.parse(v):LocalDate.parse(v,DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT));put(f,d.toString(),Fact.CONFIRMED);}
   case DOCUMENT -> {
    Document d=switch(v){case "Completo"->Document.COMPLETE;case "Parcial"->Document.PARTIAL;case "Não tenho"->Document.NONE;default->throw new IllegalArgumentException("Selecione uma opção");};
    values.put(f,v);session.document(d);session.needsReconstruction(d==Document.NONE,d==Document.NONE,d==Document.NONE);
   }
   case RETURN -> {
    ReturnMode m=switch(v){case "Dirigindo"->ReturnMode.DRIVING;case "Embarcado no guincho"->ReturnMode.TOWED;case "Outro meio"->ReturnMode.OTHER;case "Sem retorno"->ReturnMode.NONE;default->throw new IllegalArgumentException("Selecione uma opção");};
    values.put(f,v);session.returnMode(m);
   }
   case DEPARTURE,RETURN_TIME -> {
    String clock=v.replaceFirst("^~\\s*","");
    LocalTime.parse(clock,DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT));
    put(f,v,Fact.CONFIRMED);
   }
   case STAY -> {int mins=Integer.parseInt(v);if(mins<0||mins>10080)throw new IllegalArgumentException("Permanência inválida");put(f,Integer.toString(mins),Fact.CONFIRMED);}
   case VEHICLE,ROUTE,RETURN_ROUTE -> put(f,v,Fact.CONFIRMED);
   default -> throw new IllegalStateException("Depende de evidência do processamento");
  }
  responses.merge(f,1,Integer::sum);
 }
 public void unknown(Field f){
  require(f);if(f==Field.APPOINTMENT||f==Field.DOCUMENT)throw new IllegalArgumentException("Guardar como pendente");values.put(f,"Não lembro");
  if(f==Field.RETURN)session.unknownReturn();
  else session.set(f,Fact.UNKNOWN);
  responses.merge(f,1,Integer::sum);unknownResponses++;
 }
 /** Resume an explicitly unknown answer without inventing missing data. */
 public void resume(Field f){
  if(session.fact(f)!=Fact.UNKNOWN)throw new IllegalStateException("Não há pendência");
  values.remove(f);session.set(f,Fact.MISSING);
 }
}
