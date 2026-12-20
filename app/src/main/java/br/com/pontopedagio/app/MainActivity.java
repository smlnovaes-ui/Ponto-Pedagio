package br.com.pontopedagio.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import android.text.InputType;
import br.com.pontopedagio.core.Intake;
import br.com.pontopedagio.core.PonteEvidencePilot;
import br.com.pontopedagio.core.AppointmentHints;
import br.com.pontopedagio.core.Extractor;
import br.com.pontopedagio.core.Nexus;
import br.com.pontopedagio.core.ResearchRecovery;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import br.com.pontopedagio.core.ImportReview;
import br.com.pontopedagio.core.Association;
import br.com.pontopedagio.core.AssociationLedger;

public final class MainActivity extends Activity {
 private final int navy=Color.rgb(23,54,93);
 private static final double LORENA_LATITUDE=-22.7338d, LORENA_LONGITUDE=-45.1243d, PRIORITY_RADIUS_KM=1000d;
 private boolean showExcluded=false; private LinearLayout root; private Intake intake=new Intake();
 private final ArrayList<String> fields=new ArrayList<>(),answers=new ArrayList<>();
 private String pendingShare="",documentKind="",documentUri="",statementText="";
 private static final int PICK=10, SAVE_PDF=11, SAVE_HISTORICAL=12;
 private java.nio.file.Path historicalExport;
 private String pendingField="",pendingValue="";
 private br.com.pontopedagio.core.ReportDocument.Approved pdfApproval;
 private String pdfName="";
 private String draftId=java.util.UUID.randomUUID().toString();
 private boolean storageBlocked;
 private br.com.pontopedagio.core.SupervisedLearning learning(){return new br.com.pontopedagio.core.SupervisedLearning(new java.io.File(getFilesDir(),"public-learning-v1").toPath(),java.time.Clock.systemUTC());}
 private br.com.pontopedagio.core.AdaptiveMemory adaptive(){return new br.com.pontopedagio.core.AdaptiveMemory(new java.io.File(getFilesDir(),"adaptive-memory-v1").toPath());}
 private br.com.pontopedagio.core.SharedResearchMemory researchMemory(){return new br.com.pontopedagio.core.SharedResearchMemory(new java.io.File(getFilesDir(),"public-research-v1").toPath(),java.time.Clock.systemUTC());}
 private br.com.pontopedagio.core.DraftStore store(){return new br.com.pontopedagio.core.DraftStore(new java.io.File(getFilesDir(),"drafts-v1").toPath());}
 private final Set<String> selected=new HashSet<>(), confirmedKinds=new HashSet<>();
 private boolean reviewed=false;
 private final ArrayList<String> documents=new ArrayList<>();
 private Extractor.Statement imported(){return br.com.pontopedagio.core.StatementCoverage.merge(documents.isEmpty()?List.of(statementText):documents);}
 private void addDocument(String text){if(!documents.contains(text))documents.add(text);statementText=text;selected.clear();confirmedKinds.clear();reviewed=false;}
 private void acceptDocument(String text,String kind){boolean supplement=fields.contains("DOCUMENT");if(supplement&&documents.contains(text)){if(kind.equals("Completo")&&intake.value(Nexus.Field.DOCUMENT).equals("Parcial")){intake.supplementDocument(kind);selected.clear();confirmedKinds.clear();reviewed=false;show();}else Toast.makeText(this,"Extrato já importado.",Toast.LENGTH_LONG).show();return;}var parsed=ImportReview.parse(text);adaptive().statement(parsed);observeQuality(br.com.pontopedagio.core.SpecialistKnowledge.Capability.EXTRACT_TRACE,br.com.pontopedagio.core.QualityEvaluator.statement(parsed));addDocument(text);if(supplement){intake.supplementDocument(kind);show();}else answer(Nexus.Field.DOCUMENT,kind);}
 private AssociationLedger ledger(){return new AssociationLedger(new java.io.File(getFilesDir(),"association-v1.txt").toPath());}
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  NationalCatalogScheduler.ensure(this);
  boolean incoming=(Intent.ACTION_SEND.equals(getIntent().getAction())||Intent.ACTION_SEND_MULTIPLE.equals(getIntent().getAction()))&&state==null;
  try{String requested=state==null?null:state.getString("draftId");if(requested==null&&!incoming)requested=store().active().orElse(null);
   if(requested!=null){draftId=requested;restoreDraft(store().load(draftId));}
   else if(incoming){String share=getIntent().getStringExtra(Intent.EXTRA_TEXT);if(share!=null)pendingShare=share;}
  }catch(Exception e){storageBlocked=true;Toast.makeText(this,"Rascunho não pôde ser lido. Dados anteriores preservados.",Toast.LENGTH_LONG).show();}
  show();
  if(incoming)readSharedBatch();
 }
 private void readSharedBatch(){
  var uris=getIntent().<android.net.Uri>getParcelableArrayListExtra(Intent.EXTRA_STREAM);
  if(uris==null&&Intent.ACTION_SEND.equals(getIntent().getAction())){android.net.Uri single=getIntent().getParcelableExtra(Intent.EXTRA_STREAM);if(single!=null){uris=new ArrayList<>();uris.add(single);}}
  if(uris==null||uris.isEmpty())return; final var sharedUris=uris;
  if(uris.size()>10){Toast.makeText(this,"Envie até dez anexos por vez.",Toast.LENGTH_LONG).show();return;}
  final Intake owner=intake;var progress=new android.app.ProgressDialog(this);progress.setMessage("Lendo documentos recebidos…");progress.setCancelable(false);progress.show();
  new Thread(()->{var statements=new ArrayList<String>();var other=new ArrayList<String>();int failures=0;
   for(var uri:sharedUris)try{String t=LocalDocumentReader.read(this,uri);if(t.isBlank())throw new IllegalArgumentException();if(!ImportReview.parse(t).transactions().isEmpty())statements.add(t);else other.add(t);}catch(Exception ex){failures++;}
   final int errors=failures;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();if(intake!=owner)return;
    for(String t:statements)addDocument(t);
    for(String t:other){var parsed=Extractor.appointment(t);if(pendingShare.isBlank()&&parsed.field(Extractor.Field.ASSISTANCE).value().isPresent())pendingShare=t;else if(!ImportReview.plate(t).isBlank())batchPlateHints.add(ImportReview.plate(t));}
    show();if(errors>0)Toast.makeText(this,errors+" anexo(s) não lido(s); confira os originais.",Toast.LENGTH_LONG).show();
   });
  }).start();
 }
 private final ArrayList<String> batchPlateHints=new ArrayList<>();
 private Bundle snapshot(){Bundle b=new Bundle();b.putStringArrayList("fields",fields);b.putStringArrayList("answers",answers);b.putString("share",pendingShare);b.putString("pendingField",pendingField);b.putString("pendingValue",pendingValue);b.putString("kind",documentKind);b.putString("uri",documentUri);b.putString("statement",statementText);b.putString("replacementDocument",intake.value(Nexus.Field.DOCUMENT));intake.recovery().ifPresent(r->b.putString("recoveryCause",r.cause().name()));b.putString("recoveryHint",intake.recoveryHint());b.putBoolean("recoveryAnswered",intake.recoveryAnswered());b.putStringArrayList("documents",documents);b.putStringArrayList("batchPlateHints",batchPlateHints);if(intake.tripEnd()!=null)b.putString("tripEnd",intake.tripEnd().toString());b.putStringArrayList("selected",new ArrayList<>(selected));b.putStringArrayList("routeHypotheses",new ArrayList<>(br.com.pontopedagio.core.RouteDraft.capture(intake)));b.putBoolean("reviewed",reviewed);b.putStringArrayList("kinds",new ArrayList<>(confirmedKinds));return b;}
 private void persist(){
  if(storageBlocked)return;
  try{var b=snapshot();var values=new HashMap<String,String>();var lists=new HashMap<String,List<String>>();for(String key:b.keySet()){Object x=b.get(key);if(x instanceof ArrayList)lists.put(key,b.getStringArrayList(key));else if(x!=null)values.put(key,x.toString());}store().save(draftId,new br.com.pontopedagio.core.DraftStore.Snapshot(values,lists));}
  catch(Exception e){Toast.makeText(this,"Não foi possível salvar o rascunho.",Toast.LENGTH_LONG).show();}
 }
 private void restoreDraft(br.com.pontopedagio.core.DraftStore.Snapshot draft){
  Bundle state=new Bundle();draft.values().forEach((k,v)->{if(k.equals("reviewed")||k.equals("recoveryAnswered"))state.putBoolean(k,Boolean.parseBoolean(v));else state.putString(k,v);});draft.lists().forEach((k,v)->state.putStringArrayList(k,new ArrayList<>(v)));
   ArrayList<String> f=state.getStringArrayList("fields"),a=state.getStringArrayList("answers");
   if(f!=null&&a!=null){for(int i=0;i<f.size();i++){Nexus.Field field=Nexus.Field.valueOf(f.get(i));if(a.get(i).equals("~unknown"))intake.unknown(field);else intake.answer(field,a.get(i));fields.add(f.get(i));answers.add(a.get(i));}}
   pendingField=state.getString("pendingField","");pendingValue=state.getString("pendingValue","");pendingShare=state.getString("share","");documentKind=state.getString("kind","");documentUri=state.getString("uri","");statementText=state.getString("statement","");
   var plateHints=state.getStringArrayList("batchPlateHints");if(plateHints!=null)batchPlateHints.addAll(plateHints);var docs=state.getStringArrayList("documents");if(docs!=null)documents.addAll(docs);else if(!statementText.isEmpty())documents.add(statementText);
   String replacement=state.getString("replacementDocument","");if(!replacement.isEmpty()&&!replacement.equals(intake.value(Nexus.Field.DOCUMENT))&&!replacement.equals("Não tenho"))intake.supplementDocument(replacement);
   String end=state.getString("tripEnd","");if(!end.isEmpty())intake.tripEnd(LocalDate.parse(end));
   var saved=state.getStringArrayList("selected");if(saved!=null)selected.addAll(saved);reviewed=state.getBoolean("reviewed");var kinds=state.getStringArrayList("kinds");if(kinds!=null)confirmedKinds.addAll(kinds);if(reviewed)try{intake.confirmImport(imported(),selected,confirmedKinds,ledger());}catch(Exception ex){reviewed=false;}
     String recovery=state.getString("recoveryCause","");if(!recovery.isEmpty())intake.restoreRecovery(ResearchRecovery.Cause.valueOf(recovery),state.getString("recoveryHint",""),state.getBoolean("recoveryAnswered"));
   intake.next();br.com.pontopedagio.core.RouteDraft.restore(intake,state.getStringArrayList("routeHypotheses"));
 }
 private void resetDraft(){showExcluded=false;intake=new Intake();fields.clear();answers.clear();documents.clear();batchPlateHints.clear();selected.clear();confirmedKinds.clear();reviewed=false;pendingField="";pendingValue="";historicalExport=null;pendingShare="";documentKind="";documentUri="";statementText="";pdfApproval=null;pdfName="";storageBlocked=false;}
 private void draftMenu(){
  try{var ids=store().list();var names=new ArrayList<String>();for(String id:ids){try{var d=store().load(id);var f=d.lists().getOrDefault("fields",List.of());var a=d.lists().getOrDefault("answers",List.of());int ix=f.indexOf("APPOINTMENT");String text=ix>=0&&ix<a.size()?a.get(ix).replaceAll("\\s+"," ").strip():"Rascunho sem chamado";names.add(text.substring(0,Math.min(80,text.length()))+(id.equals(draftId)?" (atual)":""));}catch(Exception e){names.add("Rascunho indisponível");}}
   new AlertDialog.Builder(this).setTitle("Atendimentos salvos").setItems(names.toArray(new String[0]),(d,w)->{try{var snapshot=store().load(ids.get(w));persist();resetDraft();draftId=ids.get(w);restoreDraft(snapshot);show();}catch(Exception e){storageBlocked=true;show();Toast.makeText(this,"Não foi possível abrir; dados preservados.",Toast.LENGTH_LONG).show();}}).setNegativeButton("Fechar",null).show();
  }catch(Exception e){Toast.makeText(this,"Histórico indisponível.",Toast.LENGTH_LONG).show();}
 }
 @Override public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);persist();b.putString("draftId",draftId);}
 @Override protected void onPause(){persist();super.onPause();}
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private void label(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(6),0,dp(6));root.addView(v);}
 private android.graphics.drawable.GradientDrawable rounded(int color,int stroke){var bg=new android.graphics.drawable.GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(12));if(stroke!=0)bg.setStroke(dp(1),stroke);return bg;}
 private void button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(15);b.setMinHeight(dp(50));b.setPadding(dp(14),dp(10),dp(14),dp(10));boolean primary=s.startsWith("Confirmar")||s.equals("Continuar")||s.startsWith("Aprovar")||s.startsWith("Compartilhar")||s.equals("Importar extrato");b.setTextColor(primary?Color.WHITE:navy);b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22000000),rounded(primary?navy:Color.WHITE,primary?0:0xffd5dfe9),null));b.setStateListAnimator(null);b.setOnClickListener(v->action.run());var p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(5),0,dp(5));root.addView(b,p);}
 private <T> void catalogTask(java.util.concurrent.Callable<T> work,java.util.function.Consumer<T> done){
  var progress=new android.app.ProgressDialog(this);progress.setMessage("Consultando o catálogo local…");progress.setCancelable(false);progress.show();
  new Thread(()->{
   try{T result=work.call();runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();done.accept(result);});}
   catch(Exception e){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();new AlertDialog.Builder(this).setMessage("Não foi possível consultar o catálogo local.").setPositiveButton("OK",null).show();});}
  }).start();
 }
 private void nationalCatalogMenu(){
  catalogTask(()->nationalCatalogMessage(new NationalCatalogRepository(this)),message->{
   new AlertDialog.Builder(this).setTitle("Base nacional de pedágios").setMessage(message)
    .setPositiveButton("Atualizar agora",(d,w)->refreshNationalCatalog())
    .setNeutralButton("Consultar base offline",(d,w)->offlineCatalogLookup())
    .setNegativeButton("Fechar",null).show();
  });
 }
 private String nationalCatalogMessage(NationalCatalogRepository repository){
  var catalog=repository.load();
  var manifest=repository.manifest().orElse(null);
  String message;
  if(catalog.tolls().isEmpty())message="Nenhuma base local foi instalada ainda.";
  else{
   var today=LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo"));
   var scope=catalog.radiusCoverage(LORENA_LATITUDE,LORENA_LONGITUDE,PRIORITY_RADIUS_KM);
   var quality=br.com.pontopedagio.core.NationalCatalogQuality.inspect(catalog,today);
   var coverage=br.com.pontopedagio.core.NationalCoverageAudit.inspect(catalog,today);
   var priority=br.com.pontopedagio.core.NationalCatalogQuality.radiusStatus(catalog,today,LORENA_LATITUDE,LORENA_LONGITUDE,PRIORITY_RADIUS_KM);
   var suspendedIds=new HashSet<String>();
   for(var t:catalog.tolls())if(t.holds().stream().anyMatch(h->!today.isBefore(h.from())&&(h.through()==null||!today.isAfter(h.through()))))
    suspendedIds.add(t.id());
   long suspended=quality.issues().stream().filter(i->i.severity()==br.com.pontopedagio.core.NationalCatalogQuality.Severity.BLOCKER&&
    i.kind()==br.com.pontopedagio.core.NationalCatalogQuality.IssueKind.MISSING_CAR_TARIFF&&suspendedIds.contains(i.tollId())).count();
   String primaryCoverage=coverage.primaryStates().stream().map(s->s.uf()+" — "+s.withoutGaps()+"/"+s.active()+
    " sem lacunas | "+s.withGaps()+" com lacunas ("+s.gapsWithinRadius()+" no raio, "+s.gapsUnknownRadius()+" sem raio definido)")
    .collect(java.util.stream.Collectors.joining("\n"));
   message="Registros locais: "+catalog.tolls().size()+
    "\nTarifas de automóvel de referência: "+catalog.withCarTariff()+
    "\nUFs cobertas: "+catalog.coveredUfs().size()+"/27"+
    "\nÚltima coleta: "+catalog.retrievedAt()+"\n"+TariffWatchStore.summary(this)+
    "\nVersão local: "+(manifest==null?"sem manifesto validado":manifest.version())+
    "\nIntegridade: "+(manifest==null?"não confirmada":"hash do catálogo confirmado")+
    "\nPraças físicas: "+quality.physical()+" | Registros/regras Free Flow: "+quality.freeFlow()+
    "\nValidadores técnicos não tarifáveis: "+quality.nonCharge()+" | Isenções de automóvel: "+quality.carExemptions()+
    "\nPendências bloqueantes: "+quality.blockers()+" | Possíveis duplicidades: "+quality.duplicateCandidates()+
    "\nBloqueios por suspensão estadual: "+suspended+"\nBloqueios sem suspensão estadual: "+(quality.blockers()-suspended)+
    "\nRegistros ativos com lacunas de cobertura: "+coverage.activeWithGaps()+
    "\nFree Flow com regra pendente: "+coverage.withGap("REGRA_FREE_FLOW_PENDENTE")+
    "\n\nCobertura principal\n"+primaryCoverage+
    "\n\nRecorte prioritário: 1.000 km de Lorena/SP"+
    "\nRegistros com coordenadas dentro do recorte: "+scope.withinRadius()+
    "\nCom tarifa de automóvel no recorte: "+scope.withinRadiusWithCarTariff()+
    "\nPendências bloqueantes dentro do recorte: "+priority.blockersWithinRadius()+
    "\nPendências fora do recorte: "+priority.blockersOutsideRadius()+" | sem coordenadas: "+priority.blockersWithoutCoordinates()+
    "\nSem coordenadas na fonte: "+scope.withoutCoordinates()+" (mantidas na base; não entram na contagem do raio)."+
    "\nLacunas dentro do raio: "+coverage.gapInRadius()+" | raio indeterminado: "+coverage.gapUnknownRadius()+
    "\n\n"+(catalog.nationalCoverage()&&quality.blockers()==0&&quality.duplicateCandidates()==0&&coverage.activeWithGaps()==0?
     "Base nacional consistente para simulações; o PDF ainda exige confirmação da rota, do sentido e da vigência da tarifa.":
     "Base em ampliação: resultados com tarifa ausente, duplicidade, Free Flow sem regra ou cobertura incerta ficam bloqueados para PDF final.")+
    "\n\nA base é usada depois para qualquer origem e destino; ela não fica presa às rotas de teste.";
  }
  return message;
 }
 private void fundamentalMenu(){
  catalogTask(()->{
   var repo=new NationalCatalogRepository(this);
   return br.com.pontopedagio.core.FundamentalBase.inspect(repo.load(),
    LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")),repo.artespLocations(),repo.fundamentalProofs());
  },report->{
   new AlertDialog.Builder(this).setTitle("Base fundamental SP, RJ e MG")
    .setMessage(br.com.pontopedagio.core.FundamentalBase.summary(report))
    .setPositiveButton("Ver registros",(d,w)->fundamentalRows(report))
    .setNegativeButton("Fechar",null).show();
  });
 }
 private void fundamentalRows(br.com.pontopedagio.core.FundamentalBase.Report report){
  var rows=report.rows().stream().sorted(java.util.Comparator
   .comparing((br.com.pontopedagio.core.FundamentalBase.Row r)->r.uf())
   .thenComparing(r->r.road()).thenComparingInt(r->r.km())).toList();
  String[] titles=rows.stream().map(r->r.road()+" / "+r.uf()+" km "+r.km()/1000.0+" · "+r.gaps().size()+" pendências").toArray(String[]::new);
  new AlertDialog.Builder(this).setTitle("Registros da base fundamental").setItems(titles,(d,w)->
   new AlertDialog.Builder(this).setTitle(rows.get(w).id())
    .setMessage(br.com.pontopedagio.core.FundamentalBase.describe(rows.get(w)))
    .setPositiveButton("Voltar",(a,b)->fundamentalRows(report)).show())
   .setNegativeButton("Fechar",null).show();
 }
 private record OfflineCatalogView(br.com.pontopedagio.core.NationalTollCatalog.Catalog catalog,boolean ready){}
 private void offlineCatalogLookup(){
  catalogTask(()->{
   var catalog=new NationalCatalogRepository(this).load();
   var quality=br.com.pontopedagio.core.NationalCatalogQuality.inspect(catalog,LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")));
   return new OfflineCatalogView(catalog,catalog.nationalCoverage()&&quality.blockers()==0&&quality.duplicateCandidates()==0);
  },view->showOfflineCatalog(view.catalog(),view.ready()));
 }
 private void showOfflineCatalog(br.com.pontopedagio.core.NationalTollCatalog.Catalog catalog,boolean ready){
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),0,dp(20),0);
  TextView intro=new TextView(this);intro.setText("Consulta sem internet • "+catalog.tolls().size()+" registros locais. "+
   (ready?"Base nacional conciliada.":"Cobertura em ampliação."));form.addView(intro);
  EditText query=new EditText(this);query.setSingleLine(true);query.setHint("Praça ou rodovia");form.addView(query);
  EditText uf=new EditText(this);uf.setSingleLine(true);uf.setHint("UF (opcional)");form.addView(uf);
  EditText day=new EditText(this);day.setSingleLine(true);day.setHint("Data (AAAA-MM-DD)");
  day.setText(java.time.LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).toString());form.addView(day);
  EditText vehicle=new EditText(this);vehicle.setSingleLine(true);vehicle.setInputType(InputType.TYPE_CLASS_NUMBER);
  vehicle.setHint("Categoria da tabela (1: automóvel)");vehicle.setText("1");form.addView(vehicle);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Base nacional de pedágios").setView(form)
   .setPositiveButton("Consultar",null).setNeutralButton("Atualizar base",(d,w)->refreshNationalCatalog()).setNegativeButton("Fechar",null).create();
  dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button->{
   try{
    var date=java.time.LocalDate.parse(day.getText().toString().strip());
    int category=Integer.parseInt(vehicle.getText().toString().strip());
    if(category<1||category>99)throw new IllegalArgumentException("Informe uma categoria válida");
    var results=br.com.pontopedagio.core.NationalTollCatalog.findLocal(catalog,query.getText().toString(),uf.getText().toString());
    showCatalogResults(results,category,date);
   }catch(java.time.format.DateTimeParseException e){day.setError("Use AAAA-MM-DD");}
    catch(NumberFormatException e){vehicle.setError("Informe o número da categoria");}
    catch(IllegalArgumentException e){query.setError(e.getMessage());}
  }));
  dialog.show();
 }
 private void showCatalogResults(java.util.List<br.com.pontopedagio.core.NationalTollCatalog.Toll> results,int category,java.time.LocalDate date){
  var pt=new java.util.Locale("pt","BR");
  var km=new java.text.DecimalFormat("0.###",java.text.DecimalFormatSymbols.getInstance(pt));
  var money=java.text.NumberFormat.getCurrencyInstance(pt);
  var fmt=java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu");
  var text=new StringBuilder(results.isEmpty()?"Sem registros nesse filtro. Isso não comprova ausência de pedágio.":"Data consultada: "+fmt.format(date));
  for(int i=0;i<Math.min(results.size(),60);i++){
   var t=results.get(i).at(date);var tariff=t.verifiedTariff(category,date);boolean exempt=category==1&&t.carExempt();
   text.append("\n\n").append(t.name()).append(" • ").append(t.road()).append("/").append(t.uf())
    .append(" km ").append(km.format(t.kmMeters()/1000.0)).append("\n").append(t.municipality())
    .append(" • ").append(t.concession());
   if(!t.type().isBlank())text.append(" • ").append(t.type());
   if(!t.direction().isBlank())text.append(" • Sentido: ").append(t.direction());
   text.append("\nCategoria ").append(category);
   if(category==1)text.append(" (automóvel)");
   text.append(": ").append(exempt?"passagem livre (isenção oficial)":tariff==null?"tarifa não verificada":money.format(tariff));
   if(tariff==null&&!exempt){
    var lastKnown=t.lastKnownOfficialTariff(category,date);
    if(lastKnown!=null)text.append("\nÚltima tarifa oficial conhecida: ").append(money.format(lastKnown))
     .append(" (fonte consultada em ").append(fmt.format(t.evidenceDate()))
     .append("). Valor para a data não confirmado.");
   }
   if(tariff!=null){
    text.append("\nVigência: desde ").append(fmt.format(t.validFrom()));
    if(t.validTo()!=null)text.append(" até ").append(fmt.format(t.validTo()));
    else text.append(" · sem término registrado");
    text.append("\nÚltima consulta da fonte: ").append(fmt.format(t.evidenceDate()));
   }
   if(!t.sourceUrl().isBlank())text.append("\nFonte: ").append(t.regulator().isBlank()?t.sourceKind().name():t.regulator()).append(" • ").append(t.sourceUrl());
  }
  if(results.size()>60)text.append("\n\nExibindo 60 registros. Refine o filtro.");
  new AlertDialog.Builder(this).setTitle("Resultado da consulta local").setMessage(text.toString()).setPositiveButton("Voltar",null).show();
 }
 private void refreshNationalCatalog(){
  var progress=new android.app.ProgressDialog(this);progress.setMessage("Baixando, conciliando e validando a base nacional…");progress.setCancelable(false);progress.show();
  new Thread(()->{
   var report=new NationalCatalogRepository(this).refresh();
   runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();
    String detail=report.message()+"\n\nVersão: "+(report.version().isBlank()?"anterior preservada":report.version())+
     "\nRegistros: "+report.records()+" | Tarifas de automóvel: "+report.withTariff()+
     "\nPraças físicas: "+report.physical()+" | Free Flow: "+report.freeFlow()+
     "\nCoordenadas válidas: "+report.coordinates()+" | Pendências bloqueantes: "+report.blockingIssues()+
     "\nNovas: "+report.added()+" | Alteradas: "+report.changed()+" | Removidas: "+report.removed();
    new AlertDialog.Builder(this).setTitle(report.accepted()?"Base nacional atualizada":"Atualização não aplicada").setMessage(detail).setPositiveButton("OK",null).show();
   });
  }).start();
 }
 private void menu(){String[] options={"Atendimentos salvos","Histórico de PDFs","Novo atendimento","Diagnóstico dos especialistas","Memória de aliases públicos","Serviços de mapas (configuração técnica)","Base nacional de pedágios","Consultar base offline","Simular rota e pedágios","Google Routes · teste local","Conferir reajustes","Base fundamental","Pedagogia dos agentes","Experiências e avaliação","Pesquisa de jurisdição"};new AlertDialog.Builder(this).setTitle("Ponto Pedágio").setItems(options,(d,w)->{switch(w){case 0->draftMenu();case 1->historyMenu();case 2->{persist();resetDraft();draftId=java.util.UUID.randomUUID().toString();show();}case 3->specialistDiagnostic();case 4->learningMenu();case 5->routeSettings();case 6->nationalCatalogMenu();case 7->offlineCatalogLookup();case 8->routeTollForm();case 9->googleRoutesForm();case 10->tariffCheckDialog();case 11->fundamentalMenu();case 12->pedagogyMenu();case 13->experienceMenu();case 14->jurisdictionMenu();}}).setNegativeButton("Fechar",null).show();}

 private void tariffCheckDialog(){
  new AlertDialog.Builder(this).setTitle("Conferir reajustes")
   .setMessage(TariffCheckRuns.status(this)+"\n\n"+TollResearchWorker.status(this)+"\n\n"+TariffWatchStore.summary(this)+"\n\n"+TariffWatchStore.stateCoverage(this))
   .setPositiveButton("Conferir agora",(d,w)->{
    NationalCatalogScheduler.requestTariffWatch(this);
    Toast.makeText(this,"Conferência solicitada. A internet é necessária para consultar as fontes.",Toast.LENGTH_LONG).show();
   }).setNeutralButton("Ver pesquisa",(d,w)->researchDetailsDialog())
   .setNegativeButton("Fechar",null).show();
 }

 private void researchDetailsDialog(){
  var rows=TollResearchWorker.details(this);
  if(rows.isEmpty()){
   new AlertDialog.Builder(this).setTitle("Pesquisa SP/RJ/MG").setMessage("Ainda não há tentativas registradas.")
    .setPositiveButton("Voltar",(d,w)->tariffCheckDialog()).show();return;
  }
  String[] titles=rows.stream().map(TollResearchWorker.Finding::title).toArray(String[]::new);
  new AlertDialog.Builder(this).setTitle("Pesquisas registradas").setItems(titles,(d,w)->
   new AlertDialog.Builder(this).setTitle(rows.get(w).title()).setMessage(rows.get(w).detail())
    .setPositiveButton("Voltar",(a,b)->researchDetailsDialog()).show())
   .setNegativeButton("Fechar",null).show();
 }

 private void routeTollForm(){
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),0,dp(20),0);
  EditText origin=new EditText(this),destination=new EditText(this),date=new EditText(this);
  origin.setSingleLine(true);origin.setHint("Origem, ex. Lorena/SP");
  destination.setSingleLine(true);destination.setHint("Destino, ex. Vitória/ES");
  date.setSingleLine(true);date.setHint("Data AAAA-MM-DD");date.setText(LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).toString());
  form.addView(origin);form.addView(destination);form.addView(date);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Simular rota e pedágios")
   .setMessage("Informe cidade/UF ou endereço completo. Cidade/UF usa um ponto de referência da cidade.")
   .setView(form).setNegativeButton("Cancelar",null).setNeutralButton("Abrir rota no Google Maps",null)
   .setPositiveButton("Pesquisar",null).create();
  dialog.setOnShowListener(v->{
   dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button->{
    String a=origin.getText().toString().strip(),b=destination.getText().toString().strip();
    if(a.isBlank()||b.isBlank()){Toast.makeText(this,"Informe origem e destino.",Toast.LENGTH_LONG).show();return;}
    LocalDate day;try{day=LocalDate.parse(date.getText().toString().strip());}catch(RuntimeException e){date.setError("Use AAAA-MM-DD");return;}
    dialog.dismiss();searchTollRoute(a,b,day);
   });
   dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(button->{
    String a=origin.getText().toString().strip(),b=destination.getText().toString().strip();
    if(a.length()<2||a.length()>250){origin.setError("Informe a origem (2 a 250 caracteres)");return;}
    if(b.length()<2||b.length()>250){destination.setError("Informe o destino (2 a 250 caracteres)");return;}
    chooseGoogleMapsLeg(a,b);
   });
  });dialog.show();
 }
 private void chooseGoogleMapsLeg(String origin,String destination){
  new AlertDialog.Builder(this).setTitle("Abrir rota no Google Maps")
   .setMessage("A opção escolhida abre os endereços no Google Maps. Não importa pedágios nem usa a data da consulta.")
   .setPositiveButton("Ida",(d,w)->openGoogleMaps(origin,destination))
   .setNeutralButton("Volta",(d,w)->openGoogleMaps(destination,origin))
   .setNegativeButton("Cancelar",null).show();
 }
 private void openGoogleMaps(String origin,String destination){
  var uri=new android.net.Uri.Builder().scheme("https").authority("www.google.com").path("/maps/dir/")
   .appendQueryParameter("api","1").appendQueryParameter("origin",origin)
   .appendQueryParameter("destination",destination).appendQueryParameter("travelmode","driving").build();
  try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}
  catch(android.content.ActivityNotFoundException e){Toast.makeText(this,"Google Maps indisponível.",Toast.LENGTH_LONG).show();}
 }
 private void searchTollRoute(String origin,String destination,LocalDate day){
  var prefs=getSharedPreferences("routing",MODE_PRIVATE);
  var progress=new android.app.ProgressDialog(this);progress.setMessage("Pesquisando ida, volta e pedágios…");progress.setCancelable(false);progress.show();
  new Thread(()->{
   try{
    var cached=br.com.pontopedagio.core.LocalRouteCache.roundTrip(origin,destination,path->{
     try(var in=getAssets().open(path);var out=new java.io.ByteArrayOutputStream()){
      byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>4_000_000)throw new java.io.IOException("Cache extenso");out.write(buf,0,n);}
      return out.toString("UTF-8");
     }
    });
    br.com.pontopedagio.core.RouteWorkflow.RoundTrip result;
    if(cached.isPresent())result=cached.get();
    else{
     if(!hasMapServices())throw new IllegalStateException("Mapas locais não configurados");
     result=br.com.pontopedagio.core.RouteTollPlanner.search(origin,destination,
      java.net.URI.create(prefs.getString("geo",BuildConfig.MAP_GEOCODER)),java.net.URI.create(prefs.getString("router",BuildConfig.MAP_ROUTER)),
      br.com.pontopedagio.core.RoutingClient::https);
    }
    runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();
     chooseTollRoute(origin,destination,day,result.outbound(),result.inbound(),null);});
   }catch(RuntimeException e){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();new AlertDialog.Builder(this).setMessage("Pesquisa de rota indisponível. Confira os serviços de mapas e tente novamente.").setPositiveButton("OK",null).show();});}
  }).start();
 }
 private void chooseTollRoute(String origin,String destination,LocalDate day,br.com.pontopedagio.core.RouteWorkflow.Outcome outbound,
  br.com.pontopedagio.core.RouteWorkflow.Outcome inbound,br.com.pontopedagio.core.OpenRouting.Geometry selected){
  var leg=selected==null?outbound:inbound;
  if(leg.alternatives().isEmpty()){
   new AlertDialog.Builder(this).setTitle(selected==null?"Ida":"Retorno").setMessage(leg.message()).setPositiveButton("OK",null).show();return;
  }
  String[] options=new String[leg.alternatives().size()];
  for(int i=0;i<options.length;i++){var g=leg.alternatives().get(i);options[i]=String.format(new Locale("pt","BR"),"Rota %d · %.1f km · %.0f min",i+1,g.distanceMeters()/1000,g.durationSeconds()/60);}
  new AlertDialog.Builder(this).setTitle(selected==null?"Escolha a ida":"Escolha a volta").setItems(options,(d,w)->{
   var geometry=leg.alternatives().get(w);
   if(selected==null)chooseTollRoute(origin,destination,day,outbound,inbound,geometry);
   else {
    boolean local=outbound.message().startsWith("Rota local armazenada") || getSharedPreferences("routing",MODE_PRIVATE).getString("router",BuildConfig.MAP_ROUTER).startsWith("http://127.0.0.1:");
    flowOptionsDialog(origin,destination,day,selected,geometry,local);
   }
  }).setNegativeButton("Cancelar",null).show();
 }
 private void showTollRoute(String origin,String destination,LocalDate day,br.com.pontopedagio.core.OpenRouting.Geometry ida,br.com.pontopedagio.core.OpenRouting.Geometry volta){
  showTollRoute(origin,destination,day,ida,volta,false);
 }
 private void flowOptionsDialog(String origin,String destination,LocalDate day,br.com.pontopedagio.core.OpenRouting.Geometry ida,
  br.com.pontopedagio.core.OpenRouting.Geometry volta,boolean local){
  var empty=br.com.pontopedagio.core.FlowRouteOptions.empty();
  if(java.util.stream.Stream.concat(ida.roads().stream(),volta.roads().stream()).noneMatch(r->r.equals("BR-116")||r.equals("BR-101"))){
   showTollRoute(origin,destination,day,ida,volta,local,empty,empty);return;
  }
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(18),0,dp(18),0);
  EditText departure=new EditText(this),returnDeparture=new EditText(this),out=new EditText(this),back=new EditText(this);
  departure.setSingleLine();departure.setHint("Saída da ida · AAAA-MM-DDTHH:mm");
  returnDeparture.setSingleLine();returnDeparture.setHint("Saída da volta · AAAA-MM-DDTHH:mm");
  out.setHint("Trechos da ida, um por linha");back.setHint("Trechos da volta, um por linha");
  form.addView(departure);form.addView(returnDeparture);
  TextView help=new TextView(this);
  help.setText("Dutra metropolitana · informe cada trecho na expressa. Exemplo: RJ1@2026-12-18T08:00@UTIL. Para trecho parcial, acrescente @ENTRADA_M@SAIDA_M (km em metros). O valor parcial permanece estimado. Tipos: UTIL, SABADO, DOMINGO, IDA_FERIADO, EMENDA, VOLTA_FERIADO.");
  form.addView(help);form.addView(out);form.addView(back);
  CheckBox confirmed=new CheckBox(this);confirmed.setText("Confirmo os trechos na expressa, sem isenção pela praça de Arujá.");form.addView(confirmed);
  ScrollView scroll=new ScrollView(this);scroll.addView(form);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Horários e Free Flow")
   .setMessage("Dados opcionais. Os horários de passagem são estimados a partir da saída. Trechos sem confirmação continuam pendentes.")
   .setView(scroll).setNegativeButton("Sem dados adicionais",(d,w)->showTollRoute(origin,destination,day,ida,volta,local,empty,empty))
   .setPositiveButton("Calcular",null).create();
  dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   try{
    var a=br.com.pontopedagio.core.FlowRouteOptions.parse(departure.getText().toString(),out.getText().toString(),confirmed.isChecked());
    var b=br.com.pontopedagio.core.FlowRouteOptions.parse(returnDeparture.getText().toString(),back.getText().toString(),confirmed.isChecked());
    if(a.departure()!=null&&!a.departure().toLocalDate().equals(day))throw new IllegalArgumentException("A data de saída da ida deve corresponder à data da consulta.");
    if(TariffWatchStore.dutraRulePending(this)&&(!a.traversals().isEmpty()||!b.traversals().isEmpty()))
     throw new IllegalArgumentException("A tabela da Dutra mudou e aguarda revisão.");
    dialog.dismiss();showTollRoute(origin,destination,day,ida,volta,local,a,b);
   }catch(RuntimeException e){Toast.makeText(this,e.getMessage()==null?"Confira os dados informados.":e.getMessage(),Toast.LENGTH_LONG).show();}
  }));
  dialog.show();
 }
 private void showTollRoute(String origin,String destination,LocalDate day,br.com.pontopedagio.core.OpenRouting.Geometry ida,br.com.pontopedagio.core.OpenRouting.Geometry volta,boolean local){
  showTollRoute(origin,destination,day,ida,volta,local,br.com.pontopedagio.core.FlowRouteOptions.empty(),br.com.pontopedagio.core.FlowRouteOptions.empty());
 }
 private void showTollRoute(String origin,String destination,LocalDate day,br.com.pontopedagio.core.OpenRouting.Geometry ida,
  br.com.pontopedagio.core.OpenRouting.Geometry volta,boolean local,br.com.pontopedagio.core.FlowRouteOptions outbound,
  br.com.pontopedagio.core.FlowRouteOptions inbound){
  var progress=new android.app.ProgressDialog(this);progress.setMessage("Calculando pedágios no catálogo local…");progress.setCancelable(false);progress.show();
  new Thread(()->{
   String message;
   var mapPoints=new ArrayList<br.com.pontopedagio.core.RouteTollPlanner.MapPoint>();
   try{
    var repository=new NationalCatalogRepository(this);var baseCatalog=repository.load();
    var catalog=JurisdictionResearch.withDiscovered(this,ida,baseCatalog,day);
    var backCatalog=JurisdictionResearch.withDiscovered(this,volta,baseCatalog,inbound.departure()==null?day:inbound.departure().toLocalDate());
    message=br.com.pontopedagio.core.RouteTollPlanner.describeRoundTrip(origin,destination,ida,volta,catalog,backCatalog,day,repository.artespLocations(),outbound,inbound);
    if(TariffWatchStore.hasPending(this))message="Acompanhamento nacional com fontes ou atos pendentes de revisão. Confira Menu → Conferir reajustes.\n\n"+message;
    if(local)message="Dados de rota © OpenStreetMap contributors (ODbL)\nhttps://www.openstreetmap.org/copyright\n\n"+message;
    for(var p:br.com.pontopedagio.core.RouteTollPlanner.mapPoints(ida,catalog,day))mapPoints.add(new br.com.pontopedagio.core.RouteTollPlanner.MapPoint("Ida · "+p.label(),p.latitude(),p.longitude()));
    for(var p:br.com.pontopedagio.core.RouteTollPlanner.mapPoints(volta,backCatalog,day))mapPoints.add(new br.com.pontopedagio.core.RouteTollPlanner.MapPoint("Volta · "+p.label(),p.latitude(),p.longitude()));
   }catch(RuntimeException e){message="Não foi possível avaliar as passagens com o catálogo disponível.";}
   final String result=message;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();
    var dialog=new AlertDialog.Builder(this).setTitle("Pedágios da rota").setMessage(result).setPositiveButton("Fechar",null);
    if(!mapPoints.isEmpty())dialog.setNeutralButton("Ver no mapa",(d,w)->showPassageMap(mapPoints));
    AlertDialog shown=dialog.create();shown.show();
    var active=new java.util.concurrent.atomic.AtomicBoolean(true);
    shown.setOnDismissListener(d->active.set(false));
    shown.setMessage(result+"\n\nPesquisando tarifas por trecho em segundo plano…");
    new Thread(()->{
     String detail;
     try{
      var repository=new NationalCatalogRepository(this);
      var outcome=JurisdictionResearch.tariffs(this,ida,volta,repository.load(),day,outbound,inbound,active::get);
      if(outcome==null)return;
      String calculated=result;
      {
       calculated=br.com.pontopedagio.core.RouteTollPlanner.describeRoundTrip(origin,destination,ida,volta,
        outcome.outbound(),outcome.inbound(),day,repository.artespLocations(),outbound,inbound,outcome.outboundPending(),outcome.inboundPending());
       if(TariffWatchStore.hasPending(this))calculated="Acompanhamento nacional com fontes ou atos pendentes de revisão. Confira Menu → Conferir reajustes.\n\n"+calculated;
       if(local)calculated="Dados de rota © OpenStreetMap contributors (ODbL)\nhttps://www.openstreetmap.org/copyright\n\n"+calculated;
      }
      detail=calculated+outcome.detail();
      try{
       detail+=JurisdictionResearch.benefits(this,ida,volta,outcome.outbound(),outcome.inbound(),day,active::get);
      }catch(RuntimeException e){detail+="\nPesquisa de benefícios indisponível nesta consulta.";}
     }catch(RuntimeException e){detail=result+"\nPesquisa de tarifas indisponível nesta consulta.";}
     final String update=detail;runOnUiThread(()->{if(active.get()&&shown.isShowing()&&!isFinishing()&&!isDestroyed())shown.setMessage(update);});
    }).start();
   });
  }).start();
 }
 private void showPassageMap(List<br.com.pontopedagio.core.RouteTollPlanner.MapPoint> points){
  String[] labels=points.stream().map(br.com.pontopedagio.core.RouteTollPlanner.MapPoint::label).toArray(String[]::new);
  new AlertDialog.Builder(this).setTitle("Selecionar passagem ou acesso").setItems(labels,(d,w)->{
   try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(points.get(w).url())));}
   catch(android.content.ActivityNotFoundException e){Toast.makeText(this,"Nenhum aplicativo de mapa disponível.",Toast.LENGTH_LONG).show();}
  }).setNegativeButton("Fechar",null).show();
 }
 private void documentOptions(String kind){var options=new ArrayList<String>();if(!documents.isEmpty())options.add("Usar documentos recebidos");options.add("Selecionar PDF ou foto");options.add("Colar texto");new AlertDialog.Builder(this).setTitle("Importar extrato").setItems(options.toArray(new String[0]),(d,w)->{switch(options.get(w)){case "Usar documentos recebidos"->answer(Nexus.Field.DOCUMENT,kind);case "Selecionar PDF ou foto"->pick(kind);default->pasteStatement(kind);}}).setNegativeButton("Cancelar",null).show();}
 private void answer(Nexus.Field f,String v){try{intake.answer(f,v);if(f==Nexus.Field.APPOINTMENT){var parsed=Extractor.appointment(v);adaptive().appointment(parsed);observeQuality(br.com.pontopedagio.core.SpecialistKnowledge.Capability.EXTRACT_TRACE,br.com.pontopedagio.core.QualityEvaluator.appointment(parsed));}fields.add(f.name());answers.add(v);pendingField="";pendingValue="";show();}catch(RuntimeException ex){Toast.makeText(this,"Resposta inválida. Confira o formato.",Toast.LENGTH_LONG).show();}}
 private void unknown(Nexus.Field f){intake.unknown(f);fields.add(f.name());answers.add("~unknown");pendingField="";pendingValue="";show();}
 private void input(Nexus.Field f,String hint,String initial,int type){EditText e=new EditText(this);e.setHint(hint);e.setInputType(type);e.setText(pendingField.equals(f.name())?pendingValue:initial);e.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){} public void onTextChanged(CharSequence s,int st,int before,int count){pendingField=f.name();pendingValue=s.toString();}public void afterTextChanged(android.text.Editable e){}});e.setMinHeight(dp(56));root.addView(e);button("Continuar",()->answer(f,e.getText().toString()));}
 private void pick(String kind){documentKind=kind;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","image/*","text/plain"});startActivityForResult(i,PICK);}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==SAVE_HISTORICAL){if(result==RESULT_OK&&data!=null&&data.getData()!=null&&historicalExport!=null)try{byte[] bytes=java.nio.file.Files.readAllBytes(historicalExport);try(var stream=getContentResolver().openOutputStream(data.getData(),"wt")){if(stream==null)throw new java.io.IOException();stream.write(bytes);}Toast.makeText(this,"Versão histórica exportada.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"Exportação indisponível.",Toast.LENGTH_LONG).show();}historicalExport=null;return;}if(request==SAVE_PDF&&result==RESULT_OK&&data!=null&&data.getData()!=null){try{byte[] bytes=onlinePdf();try(var stream=getContentResolver().openOutputStream(data.getData(),"wt")){if(stream==null)throw new java.io.IOException("Arquivo indisponível");stream.write(bytes);}Toast.makeText(this,"PDF salvo.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"Não foi possível salvar o PDF; confira a aprovação.",Toast.LENGTH_LONG).show();}return;}if(request==PICK&&result==RESULT_OK&&data!=null&&data.getData()!=null){importFile(data.getData(),documentKind);}}
 private void pasteStatement(String kind){
  EditText e=new EditText(this);e.setHint("Cole o texto do extrato original");e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
  new AlertDialog.Builder(this).setTitle("Importar texto do extrato").setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Importar",(d,w)->{
   String text=e.getText().toString();if(text.isBlank()||text.length()>100000){Toast.makeText(this,"Texto vazio ou muito extenso nesta versão.",Toast.LENGTH_LONG).show();return;}
   var parsed=ImportReview.parse(text);
   if(parsed.transactions().isEmpty()){Toast.makeText(this,"Nenhum lançamento reconhecido; preserve o documento original.",Toast.LENGTH_LONG).show();return;}
   documentUri="";acceptDocument(text,kind);
  }).show();
 }
 private void importFile(android.net.Uri uri,String kind){
  final Intake importOwner=intake;var progress=new android.app.ProgressDialog(this);progress.setMessage("Lendo documento neste aparelho…");progress.setCancelable(false);progress.show();
  new Thread(()->{
   try{
    String text=LocalDocumentReader.read(this,uri);
    if(text.isBlank()||text.length()>100000||ImportReview.parse(text).transactions().isEmpty())throw new IllegalArgumentException("Nenhum lançamento reconhecido. Tente outro documento ou cole o texto.");
    runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();if(importOwner!=intake)return;documentUri=uri.toString();acceptDocument(text,kind);});
   }catch(Exception ex){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();new AlertDialog.Builder(this).setMessage("Não foi possível ler o documento. Tente outro arquivo ou cole o texto do extrato.").setPositiveButton("OK",null).show();});}
  }).start();
 }
 private void setTripEnd(LocalDate end){try{intake.tripEnd(end);selected.clear();confirmedKinds.clear();reviewed=false;show();}catch(RuntimeException e){Toast.makeText(this,"Data de retorno inválida.",Toast.LENGTH_LONG).show();}}
 private void showDutraPilot(){
  String origin=intake.value(Nexus.Field.ORIGIN).toLowerCase(Locale.ROOT),destination=intake.value(Nexus.Field.DESTINATION).toLowerCase(Locale.ROOT);
  if(!origin.contains("lavrinhas")||!destination.contains("rio de janeiro")||intake.selectedPassages().isEmpty())return;
  button("Investigar hipótese pela Dutra (ida e retorno)",()->{
   var result=br.com.pontopedagio.core.SequentialAssociation.correlate(intake.selectedPassages(),br.com.pontopedagio.core.DutraPilot.routeHypotheses(),java.util.Collections.emptyMap());
   StringBuilder report=new StringBuilder("Hipóteses de corredor, não rotas validadas.\n");
   if(result.alternatives().isEmpty())report.append("Sequência insuficiente ou ambígua.\n");
   int index=0;
   for(var alternative:result.alternatives()){
    report.append("\nHipótese ").append(++index).append(":\n");
    for(var pair:alternative.pairs()){
     for(var c:intake.selectedPassages())if(c.transaction().id().equals(pair.transactionId())){
      var p=pair.point().plaza();
      var cross=new br.com.pontopedagio.core.Cartografo.Crossing(p,pair.point().direction(),0,java.time.Duration.ZERO);
      var tariff=br.com.pontopedagio.core.Pesquisador.validate(cross,intake.value(Nexus.Field.CATEGORY),c.transaction().time().toLocalDate(),br.com.pontopedagio.core.DutraPilot.reviewedSnapshot());
      report.append(c.transaction().time()).append(" — ").append(p.name()).append(" (km ").append(p.kmMeters()/1000.0).append("): ").append(tariff.status()==br.com.pontopedagio.core.Pesquisador.Status.VALIDATED?String.format(new Locale("pt","BR"),"R$ %.2f",tariff.cents()/100.0):"tarifa pendente").append('\n');
     }
    }
    report.append("Registros não associados: ").append(alternative.extraIds().size()).append("; pontos sem registro: ").append(alternative.missingPoints().size()).append('\n');
   }
   report.append("\nConfirmação geográfica e pesquisa atualizada ainda são necessárias. Nenhum PDF autorizado.");
   new AlertDialog.Builder(this).setTitle("CARTÓGRAFO / PESQUISADOR").setMessage(report.toString()).setPositiveButton("OK",null).show();
  });
 }
 private void offerPonteEvidence(){
  if(!PonteEvidencePilot.supports(intake))return;
  button("Validar tarifa oficial da Ponte Rio–Niterói",()->{
   if(!internetAvailable()){Toast.makeText(this,"Conecte-se à internet para pesquisar.",Toast.LENGTH_LONG).show();return;}
   final Intake request=intake;
   final long revision=request.revision();
   var progress=new android.app.ProgressDialog(this);progress.setMessage("Conferindo ANTT e concessionária…");progress.setCancelable(false);progress.show();
   new Thread(()->{
    java.util.Optional<PonteEvidencePilot.Proposal> found;
    try{found=PonteEvidencePilot.research(request,PonteEvidencePilot::https);}catch(Exception ex){found=java.util.Optional.empty();}
    final var result=found;
    runOnUiThread(()->{
     if(isFinishing()||isDestroyed())return;progress.dismiss();
     if(intake!=request||request.revision()!=revision)return;
     if(result.isEmpty()){new AlertDialog.Builder(this).setMessage("Fontes oficiais indisponíveis ou divergentes. Tarifa permanece pendente; nenhum PDF liberado.").setPositiveButton("OK",null).show();return;}
     var proposal=result.get();
     String amount=String.format(new Locale("pt","BR"),"R$ %.2f",proposal.cents()/100.0);
     new AlertDialog.Builder(this).setTitle("Conferência da passagem").setMessage("ANTT e concessionária: "+amount+" (categoria passeio, 03/12/2026). Praça Niterói-1, BR-101/RJ, km 322,230, sentido Rio–Niterói. Confirma a passagem e que não há outros pedágios deste atendimento faltando no extrato?").setNegativeButton("Rever",null).setPositiveButton("Confirmar",(d,w)->{
      if(intake!=request||!PonteEvidencePilot.confirm(request,proposal,true,internetAvailable())){Toast.makeText(this,"Auditoria não concluída. Revise os dados e tente novamente.",Toast.LENGTH_LONG).show();return;}show();
     }).show();
    });
   }).start();
  });
 }
 private void investigateSelectedStatement(){investigateSelectedStatement(false);investigateSelectedStatement(true);}
 private void investigateSelectedStatement(boolean refresh){
  var selected=intake.selectedPassages();
  if(selected.isEmpty())return;
  button(refresh?"Atualizar fontes sem memória temporária":"Identificar praças pelo extrato",()->{
   var progress=new android.app.ProgressDialog(this);progress.setMessage("Cruzando extrato com catálogo federal…");progress.setCancelable(false);progress.show();
   final Intake requestIntake=intake;final long revision=intake.revision();final String routeHint=intake.recoveryHint();
   new Thread(()->{
    String message;ResearchRecovery.Cause cause;
    final var plan=br.com.pontopedagio.core.NexusStrategy.research(specialistKnowledge(),refresh);
    br.com.pontopedagio.core.SpecialistKnowledge.Verdict sourceVerdict=br.com.pontopedagio.core.SpecialistKnowledge.Verdict.PENDING,totalVerdict=br.com.pontopedagio.core.SpecialistKnowledge.Verdict.PENDING,geoVerdict=br.com.pontopedagio.core.SpecialistKnowledge.Verdict.PENDING;
    var usedStrategy=plan.strategy();
    try{var transactions=new ArrayList<Extractor.Transaction>();for(var c:selected)transactions.add(c.transaction());var autoLearning=new br.com.pontopedagio.core.SupervisedLearning(new java.io.File(getFilesDir(),"public-auto-learning-v1").toPath(),java.time.Clock.systemUTC());
     var journal=new br.com.pontopedagio.core.LoopJournal(new java.io.File(getFilesDir(),"loop-journal-v1").toPath());var runId=java.util.UUID.randomUUID();
     var loop=br.com.pontopedagio.core.SpecialistLoops.nexus(transactions,
      ()->br.com.pontopedagio.core.StatementInvestigation.investigate(transactions,researchMemory().provider(br.com.pontopedagio.core.StatementInvestigation.PUBLIC,plan.refresh()),learning(),autoLearning,adaptive()),
      plan.refresh()?null:()->br.com.pontopedagio.core.StatementInvestigation.investigate(transactions,br.com.pontopedagio.core.StatementInvestigation.PUBLIC,learning(),null,null),
      ()->true,(stage,attempts)->{try{journal.save(runId,br.com.pontopedagio.core.LoopJournal.Owner.NEXUS,stage,attempts);}catch(java.io.IOException|RuntimeException e){android.util.Log.w("PontoPedagio","Trilha local indisponível");}});
     if(loop.attempts().size()>1){usedStrategy=br.com.pontopedagio.core.SpecialistKnowledge.Strategy.FALLBACK;}
     var investigation=loop.value();if(investigation==null||loop.state()==br.com.pontopedagio.core.PontoLoop.State.REJECTED)throw new java.io.IOException("Investigação não validada");sourceVerdict=br.com.pontopedagio.core.OperationalEvaluator.discovery(transactions,investigation);geoVerdict=br.com.pontopedagio.core.QualityEvaluator.geography(transactions,investigation);StringBuilder out=new StringBuilder();
     for(int i=0;i<investigation.matches().size();i++){var c=selected.get(i);var r=investigation.matches().get(i);
      out.append(c.transaction().time()).append(" — ").append(c.transaction().description()).append("\n").append(r.reason()).append("\n");
      for(var p:ResearchRecovery.narrow(r,routeHint)){out.append("• ").append(p.name()).append(" | ").append(p.road()).append("/").append(p.uf()).append(" km ").append(p.kmMeters()/1000.0).append(" | ").append(p.concession()).append("\n");if(out.length()>18000)break;}
      if(out.length()>18000){out.append("Lista truncada.\n");break;}
     }
     var journey=br.com.pontopedagio.core.StatementJourney.analyze(transactions,investigation.matches());
     out.append("\nSequência observada (não é rota comprovada): ").append(journey.passages().size()).append(" passagens.\n");
     for(var leg:journey.legs()){if(out.length()>18000)break;out.append(leg.elapsedSeconds()/60).append(" min entre registros. ").append(leg.reason()).append("\n");}
     for(var warning:journey.warnings())if(out.length()<18000)out.append(warning).append("\n");
     for(var discovery:investigation.discoveries()){if(out.length()>18000)break;out.append("\n").append(discovery.concession()).append(": ").append(discovery.reason()).append("\n");for(var link:discovery.sources()){if(out.length()>18000)break;out.append(link.label()).append(": ").append(link.url()).append("\n");}}
     var findings=br.com.pontopedagio.core.TariffInvestigation.investigate(investigation,br.com.pontopedagio.core.SourceDiscovery::fetchTariff);
     for(var finding:findings){if(out.length()>18000)break;out.append("\nFonte tarifária: ").append(finding.link().url()).append("\n").append(finding.reason()).append("\n");for(var tariff:finding.candidates()){if(out.length()>18000)break;out.append("Praça ").append(tariff.plazaNumber()).append(": ").append(String.format(new Locale("pt","BR"),"R$ %.2f",tariff.cents()/100.0)).append(" (candidato)\n");}}
     var historical=br.com.pontopedagio.core.TariffHistory.discover(investigation,transactions,new br.com.pontopedagio.core.TariffHistory.Provider(){
      public br.com.pontopedagio.core.SourceDiscovery.Page revisions(br.com.pontopedagio.core.SourceDiscovery.Link link)throws java.io.IOException{return br.com.pontopedagio.core.SourceDiscovery.fetchRevisions(link);}
      public br.com.pontopedagio.core.SourceDiscovery.Page year(br.com.pontopedagio.core.SourceDiscovery.HistoryLink link)throws java.io.IOException{return br.com.pontopedagio.core.SourceDiscovery.fetchHistoryYear(link);}
     });
     for(var history:historical){if(out.length()>18000)break;out.append("\nPesquisa histórica: ").append(history.reason()).append("\n");for(var doc:history.documents()){if(out.length()>18000)break;out.append(doc.label()).append(": ").append(doc.url()).append("\n");}}
     int actBudget=4;
     var seenActs=new java.util.HashSet<java.net.URI>();
     for(var history:historical)for(var doc:history.documents()){
      if(actBudget<=0||out.length()>18000)break;
      if(!seenActs.add(doc.url()))continue;actBudget--;
      try{
       byte[] bytes=br.com.pontopedagio.core.SourceDiscovery.fetchHistoryDocument(doc);
       com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(getApplicationContext());
       try(var pdf=com.tom_roush.pdfbox.pdmodel.PDDocument.load(bytes)){
        if(pdf.getNumberOfPages()>30)throw new java.io.IOException("Limite de páginas");
        var stripper=new com.tom_roush.pdfbox.text.PDFTextStripper();stripper.setSortByPosition(true);
        var act=br.com.pontopedagio.core.RegulatoryActReader.parse(doc,java.time.Instant.now(),bytes,stripper.getText(pdf));
        out.append("\nAto: ").append(doc.label()).append("\n").append(act.reason()).append("\n");
        if(act.effective()!=null)out.append("Início candidato: ").append(act.effective()).append("\n");
        for(var row:act.rows())out.append("P").append(row.plazaNumber()).append(": ").append(String.format(new Locale("pt","BR"),"R$ %.2f",row.cents()/100.0)).append(" (candidato do ato)\n");
       }
      }catch(Exception e){out.append("\nAto não interpretado: ").append(doc.label()).append("\n");}
     }
     if(actBudget==0)out.append("\nLimite da rodada de atos atingido; pesquisa pode estar incompleta.\n");
     var leads=new java.util.LinkedHashSet<br.com.pontopedagio.core.ResearchSources.Lead>();
     for(var match:investigation.matches())for(var plaza:match.candidates())leads.addAll(br.com.pontopedagio.core.ResearchSources.leads(plaza.uf()));
     if(leads.isEmpty())leads.addAll(br.com.pontopedagio.core.ResearchSources.leads(""));
     out.append("\nFontes complementares para investigação (não validadas para a passagem):\n");
     for(var lead:leads)out.append(lead.label()).append(": ").append(lead.url()).append("\n");
     out.append("\nNenhuma associação geográfica ou tarifa foi aprovada automaticamente.");
     var audit=br.com.pontopedagio.core.StatementAudit.evaluate(selected,Map.of(),List.of(),requestIntake.value(Nexus.Field.CATEGORY),false);adaptive().audit(audit);totalVerdict=br.com.pontopedagio.core.OperationalEvaluator.total(audit);
     out.append("\nPASCAL / ARGOS: ").append(audit.lines().size()).append(" registros selecionados; débito R$ ").append(String.format(new Locale("pt","BR"),"%.2f",audit.debitCents()/100.0)).append(". Total de reembolso bloqueado até validação.\n");
     for(var issue:audit.issues())if(out.length()<18000)out.append(issue).append("\n");
     for(var task:br.com.pontopedagio.core.CorrectiveResearch.tasks(selected,new br.com.pontopedagio.core.CorrectiveResearch.Inputs(Map.of(),List.of(),false),requestIntake.value(Nexus.Field.CATEGORY)))if(out.length()<18000)out.append("Pendência para ").append(task.owner()).append(": ").append(task.kind()).append("\n");
     if(investigation.matches().stream().anyMatch(m->m.candidates().isEmpty())){
      appendStateResearch(requestIntake,out);
     }
     message=out.toString();cause=br.com.pontopedagio.core.NexusStrategy.recovery(investigation,journey,geoVerdict);
    }catch(Exception ex){cause=ResearchRecovery.Cause.UNAVAILABLE;var fallback=new StringBuilder("Catálogo federal indisponível. Extrato preservado.\n");appendStateResearch(requestIntake,fallback);message=fallback.toString();}
    final String result=message;final var failure=cause;final var checkedSource=sourceVerdict;final var checkedStrategy=usedStrategy;final var checkedTotal=totalVerdict;final var checkedGeo=geoVerdict;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();if(intake!=requestIntake||!intake.researchFailed(revision,failure))return;
     try{
      observeQuality(br.com.pontopedagio.core.SpecialistKnowledge.Capability.GEO_CONSISTENCY,checkedGeo);
      br.com.pontopedagio.core.NexusStrategy.record(specialistKnowledge(),java.util.UUID.randomUUID(),br.com.pontopedagio.core.SpecialistKnowledge.Capability.SOURCE_DISCOVERY,checkedStrategy,checkedSource);
      br.com.pontopedagio.core.NexusStrategy.record(specialistKnowledge(),java.util.UUID.randomUUID(),br.com.pontopedagio.core.SpecialistKnowledge.Capability.TOTAL,br.com.pontopedagio.core.SpecialistKnowledge.Strategy.PRIMARY,checkedTotal);
     }catch(Exception ignored){}
     show();new AlertDialog.Builder(this).setTitle("Investigação pelo extrato").setMessage(result).setPositiveButton("OK",null).show();});
   }).start();
  });
 }
 private void appendStateResearch(Intake requestIntake,StringBuilder out){
      var ufMatcher=java.util.regex.Pattern.compile("(?i)(?:/|\\s)(SP|RJ|MG|RS)\\b").matcher(requestIntake.value(Nexus.Field.ORIGIN)+" "+requestIntake.value(Nexus.Field.DESTINATION));var ufs=new java.util.LinkedHashSet<String>();while(ufMatcher.find())ufs.add(ufMatcher.group(1).toUpperCase(java.util.Locale.ROOT));
      for(String uf:ufs)for(var finding:br.com.pontopedagio.core.StateResearch.crawl(uf,br.com.pontopedagio.core.StateResearch::https,6)){if(out.length()>18000)break;out.append("\nFonte pública: ").append(finding.source()).append(" — ").append(finding.status()).append("\n");for(var candidate:finding.candidates()){if(out.length()>18000)break;out.append(candidate).append("\n");}}
 }
 private void discoverConcessionSources(){
  label("Descoberta de fontes oficiais pela ANTT, sem cadastro individual de endereços.",14,Color.DKGRAY);
  EditText name=new EditText(this);name.setHint("Nome da concessionária");root.addView(name);
  button("Localizar fontes oficiais",()->{
   String query=name.getText().toString();if(query.trim().length()<3){Toast.makeText(this,"Informe a concessionária.",Toast.LENGTH_LONG).show();return;}
   var progress=new android.app.ProgressDialog(this);progress.setMessage("Pesquisando diretório ANTT…");progress.setCancelable(false);progress.show();
   new Thread(()->{String message;
    try{var directory=br.com.pontopedagio.core.SourceDiscovery.fetchDirectory();var concessions=br.com.pontopedagio.core.SourceDiscovery.concessions(directory,query);StringBuilder out=new StringBuilder();
     if(concessions.isEmpty())out.append("Nenhuma correspondência no diretório. Investigue fontes estaduais, aliases ou histórico.\n");
     for(var c:concessions.subList(0,Math.min(5,concessions.size()))){out.append(c.label()).append(" — ").append(c.status()).append("\n").append(c.url()).append("\n");
      try{var p=br.com.pontopedagio.core.SourceDiscovery.fetchConcession(c);for(var link:br.com.pontopedagio.core.SourceDiscovery.sources(p,c))out.append(link.label()).append(": ").append(link.url()).append("\n");}catch(Exception ex){out.append("Página indisponível.\n");}
     }
     out.append("\nLinks descobertos, não tarifas validadas. Nenhuma informação do atendimento foi transmitida.");message=out.toString();
    }catch(Exception ex){message="Diretório oficial indisponível. Nenhum endereço será presumido.";}
    final String result=message;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();new AlertDialog.Builder(this).setTitle("Fontes oficiais descobertas").setMessage(result).setPositiveButton("OK",null).show();});
   }).start();
  });
 }
 private void consultNationalCatalog(){
  label("Descobrir praças e concessionárias na base federal da ANTT. Resultado vazio não comprova ausência de pedágio.",14,Color.DKGRAY);
  EditText road=new EditText(this);road.setHint("Rodovia (ex.: BR-116)");root.addView(road);
  EditText uf=new EditText(this);uf.setHint("UF (opcional)");root.addView(uf);
  button("Pesquisar rodovia na ANTT",()->{
   final br.com.pontopedagio.core.NationalPlazaCatalog.Query q;
   try{q=new br.com.pontopedagio.core.NationalPlazaCatalog.Query(road.getText().toString(),uf.getText().toString(),null,null);}catch(RuntimeException ex){Toast.makeText(this,ex.getMessage(),Toast.LENGTH_LONG).show();return;}
   var progress=new android.app.ProgressDialog(this);progress.setMessage("Consultando base pública de praças…");progress.setCancelable(false);progress.show();
   new Thread(()->{
    String message;
    try{var snapshot=br.com.pontopedagio.core.PlazaCache.load(getFilesDir().toPath().resolve("antt-plazas.csv"),java.time.Instant.now(),br.com.pontopedagio.core.NationalPlazaCatalog::fetchText);var catalog=snapshot.catalog();var plazas=br.com.pontopedagio.core.NationalPlazaCatalog.find(catalog,q);StringBuilder out=new StringBuilder();
     out.append(snapshot.note()).append(" | ").append(catalog.retrievedAt()).append("\n");
     out.append("Registros encontrados: ").append(plazas.size()).append(". Linhas rejeitadas: ").append(catalog.rejected()).append(".\n");
     for(var p:plazas){if(out.length()>18000){out.append("Lista truncada; filtre por UF.\n");break;}out.append(p.name()).append(" — ").append(p.concession()).append(" | ").append(p.road()).append("/").append(p.uf()).append(" km ").append(p.kmMeters()/1000.0).append(" | ").append(p.municipality()).append(" | ").append(p.status()==br.com.pontopedagio.core.NationalPlazaCatalog.Status.ACTIVE?"Ativa na base":p.status()==br.com.pontopedagio.core.NationalPlazaCatalog.Status.INACTIVE?"Inativa na base":"Situação não informada").append(p.deactivation()==null?"":" desde "+p.deactivation()).append(" | ").append(p.direction()).append("\n");}
     out.append("\nSituação da base atual, não comprovação histórica. Tarifas e cobertura estadual ainda exigem pesquisa.");
     message=out.toString();
    }catch(Exception ex){message="Base indisponível ou formato não reconhecido. Nenhum dado será presumido.";}
    final String result=message;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();new AlertDialog.Builder(this).setTitle("Descoberta de praças — ANTT").setMessage(result).setPositiveButton("OK",null).show();});
   }).start();
  });
 }
 private void consultPublicSources(){
  label("Consulta de fontes públicas da Dutra: acesso à página não valida uma tarifa.",14,Color.DKGRAY);
  button("Consultar ANTT e concessionárias da Dutra",()->{
   var progress=new android.app.ProgressDialog(this);progress.setMessage("Consultando fontes públicas…");progress.setCancelable(false);progress.show();
   new Thread(()->{StringBuilder result=new StringBuilder();for(var source:br.com.pontopedagio.core.OfficialSources.Source.values()){try{var data=br.com.pontopedagio.core.OfficialSources.fetch(source);var parsed=br.com.pontopedagio.core.AnttTableReader.parse(data);result.append(source.name()).append(": ").append(parsed.candidates().size()).append(" tarifas candidatas; validação pendente.\n");}catch(Exception e){result.append(source.name()).append(": indisponível; tente novamente.\n");}}
    runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();new AlertDialog.Builder(this).setTitle("Fontes consultadas").setMessage(result.toString()).setPositiveButton("OK",null).show();});}).start();
  });
 }
 private void showReview(){
  var x=imported();
  String date=intake.value(Nexus.Field.DATE);
  LocalDate day=null;try{day=LocalDate.parse(date);}catch(RuntimeException ignored){}
  br.com.pontopedagio.core.StatementReview.Review review;
  try{review=ImportReview.review(x,intake.appointmentKey(),intake.value(Nexus.Field.VEHICLE),day,intake.tripEnd(),ledger().assignments(x));}catch(Exception e){label("Não foi possível consultar o histórico local. Nenhuma associação será confirmada.",16,navy);return;}
  if(day!=null){var coverage=br.com.pontopedagio.core.StatementCoverage.inspect(x,day,intake.tripEnd());if(coverage.onDate()==0)label("Nenhuma passagem na data do atendimento. Isso não comprova ausência de pedágios; confira o período ou complemente o extrato.",16,navy);}
  if(!reviewed&&day!=null){final LocalDate start=day;label("Fim da viagem: "+(intake.tripEnd()==null?"não confirmado":intake.tripEnd()),14,Color.DKGRAY);button("Retorno no mesmo dia",()->setTripEnd(start));button("Retorno no dia seguinte",()->setTripEnd(start.plusDays(1)));button("Outra data de retorno",()->{var picker=new android.app.DatePickerDialog(this,(v,y,m,d)->setTripEnd(LocalDate.of(y,m+1,d)),start.getYear(),start.getMonthValue()-1,start.getDayOfMonth());picker.show();});button("Não lembro a data de retorno",()->setTripEnd(null));}
  if(!reviewed){button("Adicionar extrato complementar",()->pick("Parcial"));button("Colar extrato complementar",()->pasteStatement("Parcial"));}
  if(!reviewed&&day!=null){
   var appointment=intake.appointment();var clock=appointment.field(Extractor.Field.SCHEDULED).value().or(()->appointment.field(Extractor.Field.ACCEPTED).value());
   if(clock.isPresent())try{var hint=br.com.pontopedagio.core.TripWindow.suggest(x,intake.value(Nexus.Field.VEHICLE),day,java.time.LocalTime.parse(clock.get()));
    if(!hint.ids().isEmpty())button("Sugerir sequência pelo horário ("+hint.ids().size()+" registros)",()->{selected.clear();for(var id:hint.ids())if(review.candidates().stream().anyMatch(c->c.transaction().id().equals(id)&&c.decision().status()!=Association.Status.INCOMPATIVEL))selected.add(id);show();});
   }catch(RuntimeException ignored){}
  }
  long eligibleCount=review.candidates().stream().filter(c->c.decision().status()!=Association.Status.INCOMPATIVEL&&c.transaction().kind()!=Extractor.Kind.NON_TOLL).count();long excluded=x.transactions().size()-eligibleCount;label(eligibleCount+" passagens candidatas",18,navy);if(excluded>0)button((showExcluded?"Ocultar":"Ver")+" outros lançamentos ("+excluded+")",()->{showExcluded=!showExcluded;show();});if(!x.unresolvedLines().isEmpty())label(x.unresolvedLines().size()+" linhas requerem revisão",14,Color.DKGRAY);
  if(eligibleCount>0)label("Confira quais passagens pertencem à viagem.",14,Color.DKGRAY);else if(day!=null){var dates=new java.util.TreeSet<LocalDate>();for(var t:x.transactions())if(t.kind()!=Extractor.Kind.NON_TOLL)dates.add(t.time().toLocalDate());if(!dates.isEmpty())label("Datas disponíveis no extrato: "+dates.stream().map(d->d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))).collect(java.util.stream.Collectors.joining(", ")),14,Color.DKGRAY);}
  for(var c:review.candidates()){
   var t=c.transaction();boolean eligible=c.decision().status()!=Association.Status.INCOMPATIVEL&&t.kind()!=Extractor.Kind.NON_TOLL;
   if(!eligible&&!showExcluded)continue;CheckBox box=new CheckBox(this);box.setText(t.time().format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))+" • "+t.plate()+" • "+t.description()+" • R$ "+String.format(new Locale("pt","BR"),"%.2f",t.debitCents()/100.0)+"\n"+c.decision().reason());
   box.setChecked(selected.contains(t.id()));box.setEnabled(eligible&&!reviewed);box.setOnCheckedChangeListener((v,on)->{if(!on){selected.remove(t.id());confirmedKinds.remove(t.id());persist();return;}if(t.kind()==Extractor.Kind.UNKNOWN&&!confirmedKinds.contains(t.id())){new AlertDialog.Builder(this).setMessage("O extrato identifica este lançamento como pedágio? "+t.description()).setNegativeButton("Não / não sei",(d,w)->box.setChecked(false)).setPositiveButton("Sim, consta como pedágio",(d,w)->{confirmedKinds.add(t.id());selected.add(t.id());persist();}).setOnCancelListener(d->box.setChecked(false)).show();}else {selected.add(t.id());persist();}});root.addView(box);
  }
  if(reviewed){label(selected.size()+" passagens associadas pelo motorista. Geografia e tarifas ainda precisam de validação.",16,navy);routePanel();button("Rever seleção",()->{reviewed=false;intake.reopenImport();show();});}
  else if(eligibleCount>0)button("Confirmar passagens selecionadas",()->{try{ImportReview.confirm(review,selected,confirmedKinds);new AlertDialog.Builder(this).setMessage("Confirmar "+selected.size()+" passagens deste atendimento? As demais serão preservadas.").setNegativeButton("Rever",null).setPositiveButton("Confirmar",(d,w)->{try{intake.confirmImport(x,selected,confirmedKinds,ledger());reviewed=true;show();}catch(Exception ex){Toast.makeText(this,"Associação indisponível ou passagem já reservada.",Toast.LENGTH_LONG).show();}}).show();}catch(RuntimeException e){new AlertDialog.Builder(this).setMessage(e.getMessage()).setPositiveButton("Rever",null).show();}});
  button("Consultar texto original importado",()->{TextView v=new TextView(this);v.setText(x.original());ScrollView scroll=new ScrollView(this);scroll.addView(v);new AlertDialog.Builder(this).setTitle("Extrato importado").setView(scroll).setPositiveButton("Fechar",null).show();});
 }
 private void extractedSummary(){
  if(intake.value(Nexus.Field.APPOINTMENT).isBlank())return;
  var a=Extractor.appointment(intake.value(Nexus.Field.APPOINTMENT));
  
  String[] labels={"Empresa","CIA","Assistência","Data","Aceite","Agendamento","Prévia","Veículo atendido","Placa atendida","Origem","Destino","Tipo de destino"};
  for(var f:Extractor.Field.values()){
   var c=a.field(f);if(c.status()==Extractor.Status.EXTRACTED||c.status()==Extractor.Status.INFERRED)label(labels[f.ordinal()]+(c.status()==Extractor.Status.INFERRED?" (sugestão)":"")+": "+c.value().orElse(""),14,Color.DKGRAY);
   else if(c.status()==Extractor.Status.CONFLICT||c.status()==Extractor.Status.INVALID)label(labels[f.ordinal()]+": informação pendente de revisão",14,navy);
  }
 }
 private void showRecovery(){
  intake.recovery().ifPresent(advice->{
   label(advice.message(),16,navy);
   if(advice.actions().contains(ResearchRecovery.Action.ROUTE_HINT)){
    EditText hint=new EditText(this);hint.setHint("Rodovias, cidades ou acessos lembrados");root.addView(hint);
    button("Informar percurso",()->{if(hint.getText().toString().isBlank())return;intake.recoveryRoute(hint.getText().toString());show();});
    button("Não me recordo",()->{intake.recoveryRoute("");show();});
   }
   if(!intake.recoveryHint().isBlank())label("Percurso informado para investigação: "+intake.recoveryHint()+". Ainda não validado.",14,Color.DKGRAY);
   if((advice.actions().contains(ResearchRecovery.Action.RETRY)||!intake.recoveryHint().isBlank())&&!intake.next().message().startsWith("Pesquisar"))investigateSelectedStatement();
  });
  if(fields.contains("DOCUMENT")){
   button("Anexar extrato ou comprovante completo",()->pick("Completo"));
   button("Anexar documentação parcial",()->pick("Parcial"));
  }
 }
 private boolean internetAvailable(){
  var manager=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
  if(manager==null)return false;var network=manager.getActiveNetwork();if(network==null)return false;
  var caps=manager.getNetworkCapabilities(network);return caps!=null&&caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)&&caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
 }
 private byte[] onlinePdf(){
  br.com.pontopedagio.core.EmissionPolicy.requireOnline(internetAvailable());
  return intake.reportPdf(pdfApproval);
 }
 private void showReport(){
  if(!internetAvailable()){label("Sem conexão. Conecte-se ao Wi-Fi ou dados móveis para emitir o PDF.",16,navy);button("Tentar novamente",this::show);return;}
  try{
   var preview=intake.reportPreview();
   var web=new android.webkit.WebView(this);web.getSettings().setJavaScriptEnabled(false);web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setBlockNetworkLoads(true);web.loadDataWithBaseURL(null,br.com.pontopedagio.core.ReportDocument.render(preview),"text/html","UTF-8",null);root.addView(web,new LinearLayout.LayoutParams(-1,dp(600)));
   button("Aprovar relatório",()->{try{if(!internetAvailable()){Toast.makeText(this,"Sem conexão. Tente novamente.",Toast.LENGTH_LONG).show();return;}pdfApproval=intake.approveReport(preview);observeQuality(br.com.pontopedagio.core.SpecialistKnowledge.Capability.DOCUMENT_FIDELITY,br.com.pontopedagio.core.QualityEvaluator.editor(intake,intake.acceptedAudit().orElseThrow(),preview.data()));pdfName=br.com.pontopedagio.core.Editor.filename(preview.data().header());store().archive(draftId,pdfName,onlinePdf());show();}catch(Exception e){Toast.makeText(this,"Não foi possível aprovar; confira os dados.",Toast.LENGTH_LONG).show();}});
  }catch(Exception e){label("Prévia indisponível: auditoria ou identificação pendente.",16,navy);}
 }
 private void saveApprovedPdf(){
  try{onlinePdf();var intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.setType("application/pdf");intent.addCategory(Intent.CATEGORY_OPENABLE);intent.putExtra(Intent.EXTRA_TITLE,pdfName);startActivityForResult(intent,SAVE_PDF);}catch(Exception e){Toast.makeText(this,"Relatório indisponível; confira a aprovação.",Toast.LENGTH_LONG).show();}
 }
 private void shareApprovedPdf(String target){
  try{byte[] pdf=onlinePdf();ReportShare.open(this,pdfName,pdf,target);}
  catch(android.content.ActivityNotFoundException e){if(target.isEmpty()){Toast.makeText(this,"Nenhum aplicativo disponível.",Toast.LENGTH_LONG).show();return;}new AlertDialog.Builder(this).setMessage("Aplicativo não disponível. Deseja escolher outro aplicativo?").setNegativeButton("Cancelar",null).setPositiveButton("Escolher aplicativo",(d,w)->shareApprovedPdf("")).show();}
  catch(Exception e){Toast.makeText(this,"Não foi possível compartilhar; confira a aprovação.",Toast.LENGTH_LONG).show();}
 }
 private void showApprovedReport(){
  try{store().archive(draftId,pdfName,onlinePdf());label("Relatório aprovado. Escolha como utilizar o PDF.",18,navy);
   button("Compartilhar pelo WhatsApp",()->shareApprovedPdf(br.com.pontopedagio.core.ShareDocument.WHATSAPP));
   button("Compartilhar pelo WhatsApp Business",()->shareApprovedPdf(br.com.pontopedagio.core.ShareDocument.BUSINESS));
   button("Compartilhar com outro aplicativo",()->shareApprovedPdf(""));
   button("Salvar PDF",this::saveApprovedPdf);
   label("Escolha o destinatário e confirme o envio no aplicativo de destino.",14,Color.DKGRAY);
  }catch(Exception e){label("Aprovação indisponível. Revise novamente o atendimento.",16,navy);}
 }
 private void historyMenu(){
  try{var versions=store().reports(draftId);if(versions.isEmpty()){Toast.makeText(this,"Nenhum PDF arquivado.",Toast.LENGTH_SHORT).show();return;}
   String[] names=versions.stream().map(p->p.getFileName().toString()).toArray(String[]::new);
   new AlertDialog.Builder(this).setTitle("Versões anteriores — não representam nova validação").setItems(names,(d,w)->{new AlertDialog.Builder(this).setMessage("Exportar esta versão histórica? Confira a vigência antes de reutilizá-la.").setNegativeButton("Cancelar",null).setPositiveButton("Salvar cópia",(a,b)->{historicalExport=versions.get(w);var intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.setType("application/pdf");intent.addCategory(Intent.CATEGORY_OPENABLE);intent.putExtra(Intent.EXTRA_TITLE,names[w]);startActivityForResult(intent,SAVE_HISTORICAL);}).show();}).setNegativeButton("Fechar",null).show();
  }catch(Exception e){Toast.makeText(this,"Histórico indisponível.",Toast.LENGTH_LONG).show();}
 }
 private br.com.pontopedagio.core.SpecialistKnowledge specialistKnowledge(){
  return new br.com.pontopedagio.core.SpecialistKnowledge(new java.io.File(getFilesDir(),"specialist-knowledge-v1").toPath());
 }
 private void observeQuality(br.com.pontopedagio.core.SpecialistKnowledge.Capability c,br.com.pontopedagio.core.SpecialistKnowledge.Verdict v){try{br.com.pontopedagio.core.NexusStrategy.record(specialistKnowledge(),java.util.UUID.randomUUID(),c,br.com.pontopedagio.core.SpecialistKnowledge.Strategy.PRIMARY,v);}catch(Exception ignored){}}
 private String publicAsset(String path)throws java.io.IOException{
  try(var in=getAssets().open(path);var out=new java.io.ByteArrayOutputStream()){
   byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){
    if(out.size()+n>2_000_000)throw new java.io.IOException("Arquivo extenso");out.write(buffer,0,n);
   }
   return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
  }
 }
 private br.com.pontopedagio.core.InvestigationMemory investigations(){
  return new br.com.pontopedagio.core.InvestigationMemory(new java.io.File(getFilesDir(),"investigation-memory-v1").toPath(),
   java.time.Clock.systemUTC());
 }
 private void experienceMenu(){
  String[] items={"Investigações locais","Avaliar rotas","Limpar memória de investigações"};
  new AlertDialog.Builder(this).setTitle("Experiências e avaliação").setItems(items,(d,w)->{
   if(w==0)experienceRows();
   else if(w==1)catalogTask(()->{
    var catalog=new NationalCatalogRepository(this).load();
    var day=LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo"));
    var smoke=br.com.pontopedagio.core.RouteEvaluation.cachedSmoke(this::publicAsset,catalog,day);
    var refs=br.com.pontopedagio.core.ReviewedRouteSuite.parse(publicAsset("route-references-v1.tsv"));
    var reviewed=br.com.pontopedagio.core.ReviewedRouteSuite.run(refs,this::publicAsset,catalog);
    return "Geometrias em cache · "+smoke.summary()+"\nReferências revisadas · "+reviewed.summary()+
     (refs.isEmpty()?"\nAinda não há referências completas homologadas.":"");
   },message->new AlertDialog.Builder(this).setTitle("Avaliação local de rotas").setMessage(message)
    .setPositiveButton("Fechar",null).show());
   else new AlertDialog.Builder(this).setMessage("Apagar somente as experiências locais? O catálogo e os relatórios serão preservados.")
    .setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(a,b)->{
     try{investigations().clear();Toast.makeText(this,"Memória de investigações limpa.",Toast.LENGTH_SHORT).show();}
     catch(Exception e){Toast.makeText(this,"Não foi possível limpar.",Toast.LENGTH_LONG).show();}
    }).show();
  }).setNegativeButton("Fechar",null).show();
 }
 private void experienceRows(){
  catalogTask(()->investigations().recent(),rows->{
   if(rows.isEmpty()){new AlertDialog.Builder(this).setMessage("Nenhuma investigação recente registrada.")
    .setPositiveButton("Fechar",null).show();return;}
   var visible=rows.stream().limit(100).toList();
   String[] titles=visible.stream().map(e->e.context().road()+"/"+e.context().uf()+" km "+e.context().km()/1000.0+
    " · "+e.verdict()).toArray(String[]::new);
   new AlertDialog.Builder(this).setTitle("Investigações recentes · até 100").setItems(titles,(d,w)->{
    var e=visible.get(w);var text=new StringBuilder(e.at().toString()).append("\nFoco · ").append(e.context().focus());
    if(e.reason()!=br.com.pontopedagio.core.InvestigationMemory.Reason.NONE)
     text.append("\nDecisão anterior · ").append(e.previousVerdict()).append("\nMotivo · ").append(e.reason()).append(" · ação sugerida · ").append(e.reason().recommended());
    for(var step:e.steps())text.append("\n").append(step.strategy()).append(" · ").append(step.result())
     .append(step.accepted()?" · fonte aceita":"").append("\n").append(step.source().isEmpty()?"URL omitida":step.source());
    new AlertDialog.Builder(this).setTitle(e.verdict().name()).setMessage(text.toString())
     .setNegativeButton("Fechar",null).setPositiveButton("Sinalizar revisão",(a,b)->{
      var reasons=Arrays.stream(br.com.pontopedagio.core.InvestigationMemory.Reason.values())
       .filter(r->r!=br.com.pontopedagio.core.InvestigationMemory.Reason.NONE).toArray(br.com.pontopedagio.core.InvestigationMemory.Reason[]::new);
      String[] labels={"Sentido incorreto","Trecho ou categoria incorretos","Vigência vencida","Duplicidade","Fontes divergentes","Outro problema"};
      new AlertDialog.Builder(this).setTitle("Motivo da revisão").setItems(labels,(x,y)->{
       try{investigations().requestReview(e.id(),reasons[y]);Toast.makeText(this,"Revisão solicitada na memória local.",Toast.LENGTH_LONG).show();}
       catch(Exception ex){Toast.makeText(this,"Não foi possível sinalizar.",Toast.LENGTH_LONG).show();}
      }).setNegativeButton("Cancelar",null).show();
     }).show();
   }).setNegativeButton("Fechar",null).show();
  });
 }
 private void pedagogyMenu(){
  var practice=new br.com.pontopedagio.core.AgentPedagogy.PracticeStore(
   new java.io.File(getFilesDir(),"agent-pedagogy-v1").toPath());
  var lessons=br.com.pontopedagio.core.AgentPedagogy.LESSONS;
  String[] names=lessons.stream().map(l->l.owner().name()+" · "+l.objective()).toArray(String[]::new);
  String progress;try{progress="Exercícios aprovados na última execução · "+practice.completed()+"/"+
   lessons.stream().mapToInt(l->l.exercises().size()).sum();}catch(Exception e){progress="Progresso indisponível";}
  new AlertDialog.Builder(this).setTitle("Pedagogia dos agentes · "+progress).setItems(names,(d,w)->{
   var l=lessons.get(w);var text=new StringBuilder(br.com.pontopedagio.core.AgentPedagogy.guidance(l.owner()));
   for(var e:l.exercises())text.append("\n\n").append(e.question()).append("\n").append(e.feedback());
   new AlertDialog.Builder(this).setTitle(l.owner().name()).setMessage(text.toString()).setPositiveButton("Fechar",null).show();
  }).setNeutralButton("Testar agentes",(d,w)->{
   try{var grades=practice.run();long ok=grades.values().stream().filter(g->g.correct()).count();
    StringBuilder result=new StringBuilder(ok+"/"+grades.size()+" exercícios aprovados.");
    for(var g:grades.values())if(!g.correct())result.append("\n").append(g.exerciseId()).append(" · ").append(g.feedback());
    result.append("\nOs exercícios não validam tarifas reais.");
    new AlertDialog.Builder(this).setTitle("Avaliação local").setMessage(result.toString()).setPositiveButton("Fechar",null).show();
   }catch(Exception e){Toast.makeText(this,"Não foi possível salvar a avaliação.",Toast.LENGTH_LONG).show();}
  }).setPositiveButton("Memória",(d,w)->{
   var memory=new br.com.pontopedagio.core.ResearchPracticeMemory(new java.io.File(getFilesDir(),"research-practice-v1").toPath());
   var text=new StringBuilder();
   try{for(var f:br.com.pontopedagio.core.AgentPedagogy.Focus.values()){
    text.append(f.name()).append(" · ").append(memory.ranks(f)).append("\n");
   }}catch(Exception e){text.append("Memória indisponível.");}
   new AlertDialog.Builder(this).setTitle("Resultados de pesquisa revisados")
    .setMessage(text.toString()).setPositiveButton("Fechar",null).show();
  }).setNegativeButton("Fechar",null).show();
 }
 private void specialistDiagnostic(){
  try{var metrics=intake.metrics();StringBuilder report=new StringBuilder("Sessão atual (respostas aceitas, não telas): "+metrics.responses()+"; campos distintos: "+metrics.distinctFields()+"; respostas repetidas ou retomadas: "+metrics.repeatedResponses()+"; não lembro: "+metrics.unknownResponses()+"; auditoria pronta: "+metrics.auditReady()+"; PDF gerado: "+metrics.pdfGenerated()+"\n\n");
   for(var agent:br.com.pontopedagio.core.Collaboration.Specialist.values()){
    var profile=specialistKnowledge().profile(agent);report.append(agent.name()).append('\n');
    String guidance=br.com.pontopedagio.core.ChatGptTollLessons.guidance(agent.name());
    if(!guidance.isEmpty())report.append("  Conferência SP/RJ/MG · ").append(guidance).append('\n');
    for(var capability:profile.capabilities()){report.append("  ").append(capability.name()).append(": ");
     for(var entry:profile.scores().get(capability).entrySet()){var score=entry.getValue();report.append(entry.getKey()).append(" ").append(score.verified()).append(" validados / ").append(score.rejected()).append(" rejeitados / ").append(score.pending()).append(" pendentes");if(score.suspended())report.append(" (suspenso)");report.append("; ");}
     report.append('\n');
    }
   }
   new AlertDialog.Builder(this).setTitle("Diagnóstico dos especialistas").setMessage(report.toString()).setPositiveButton("Fechar",null).show();
  }catch(Exception ex){Toast.makeText(this,"Diagnóstico indisponível.",Toast.LENGTH_LONG).show();}
 }
 private void learningMenu(){
  try{var rules=learning().rules();String[] labels=rules.stream().map(r->r.alias()+" → "+r.name()+" | "+r.road()+"/"+r.uf()).toArray(String[]::new);
   new AlertDialog.Builder(this).setTitle("Aliases públicos revisados").setItems(labels,(d,w)->new AlertDialog.Builder(this).setMessage("Remover esta sugestão aprendida?").setNegativeButton("Cancelar",null).setPositiveButton("Remover",(a,b)->{try{learning().revoke(rules.get(w));}catch(Exception e){Toast.makeText(this,"Não foi possível remover.",Toast.LENGTH_LONG).show();}}).show()).setNeutralButton("Revisar novo alias",(d,w)->reviewAlias()).setNegativeButton("Fechar",null).show();
  }catch(Exception e){Toast.makeText(this,"Memória de aprendizado indisponível.",Toast.LENGTH_LONG).show();}
 }
 private void reviewAlias(){
  EditText alias=new EditText(this);alias.setHint("Nome público abreviado da praça");
  new AlertDialog.Builder(this).setTitle("Aprendizado supervisionado").setMessage("Somente nome público, sem placa, cliente ou outros dados pessoais. A sugestão não valida passagens.").setView(alias).setNegativeButton("Cancelar",null).setPositiveButton("Pesquisar",(d,w)->{
   String value=alias.getText().toString().strip();if(value.isBlank())return;
   new Thread(()->{try{var catalog=br.com.pontopedagio.core.NationalPlazaCatalog.fetch();var matches=catalog.plazas().stream().filter(p->p.status()==br.com.pontopedagio.core.NationalPlazaCatalog.Status.ACTIVE&&p.name().toLowerCase(Locale.ROOT).contains(value.toLowerCase(Locale.ROOT))).limit(20).collect(java.util.stream.Collectors.toList());
    runOnUiThread(()->{if(isFinishing()||isDestroyed())return;if(matches.isEmpty()){Toast.makeText(this,"Nenhuma praça de nome compatível encontrada.",Toast.LENGTH_LONG).show();return;}
     String[] names=matches.stream().map(p->p.name()+" | "+p.road()+"/"+p.uf()+" km "+p.kmMeters()/1000.0+" | "+p.concession()).toArray(String[]::new);
     new AlertDialog.Builder(this).setTitle("Selecione a identidade pública correta").setItems(names,(a,b)->new AlertDialog.Builder(this).setMessage("Salvar "+value+" como sugestão para "+names[b]+"? A identificação continuará exigindo validação.").setNegativeButton("Cancelar",null).setPositiveButton("Aprovar alias",(x,y)->{try{learning().approve(value,matches.get(b),catalog,true);Toast.makeText(this,"Sugestão registrada.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"Sugestão não registrada: verifique conflito, catálogo e formato.",Toast.LENGTH_LONG).show();}}).show()).setNegativeButton("Cancelar",null).show();});
   }catch(Exception e){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())Toast.makeText(this,"Catálogo indisponível.",Toast.LENGTH_LONG).show();});}}).start();
  }).show();
 }
 private void googleRoutesForm(){
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);
  EditText origin=new EditText(this),destination=new EditText(this);
  origin.setSingleLine(true);destination.setSingleLine(true);
  origin.setHint("Origem, ex. Lorena/SP");destination.setHint("Destino, ex. Santos/SP");
  form.addView(origin);form.addView(destination);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Google Routes · teste local")
   .setMessage("Envia os endereços ao Google pelo servidor local USB. A consulta pode consumir cota da API. Configure o servidor antes de pesquisar.")
   .setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Consultar ida e volta",null).create();
  dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button->{
   String a=origin.getText().toString().strip(),b=destination.getText().toString().strip();
   if(a.length()<2||a.length()>250){origin.setError("Informe a origem");return;}
   if(b.length()<2||b.length()>250){destination.setError("Informe o destino");return;}
   dialog.dismiss();googleRoutesQuery(a,b);
  }));dialog.show();
 }
 private void googleRoutesQuery(String origin,String destination){
  var progress=new android.app.ProgressDialog(this);progress.setMessage("Consultando ida e volta no Google…");progress.setCancelable(false);progress.show();
  new Thread(()->{
   String message;boolean success=false;
   java.net.HttpURLConnection connection=null;
   try{
    var payload=new org.json.JSONObject().put("origin",origin).put("destination",destination).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    connection=(java.net.HttpURLConnection)new java.net.URL("http://127.0.0.1:8766/round-trip").openConnection();
    connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(5000);connection.setReadTimeout(65000);
    connection.setRequestMethod("POST");connection.setDoOutput(true);connection.setRequestProperty("Content-Type","application/json");
    connection.setFixedLengthStreamingMode(payload.length);
    try(var out=connection.getOutputStream()){out.write(payload);}
    int status=connection.getResponseCode();
    try(var in=status==200?connection.getInputStream():connection.getErrorStream()){
     if(in==null)throw new java.io.IOException("Resposta vazia");
     var bytes=new java.io.ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
     while((n=in.read(buf))!=-1){if(bytes.size()+n>65536)throw new java.io.IOException("Resposta extensa");bytes.write(buf,0,n);}
     var json=new org.json.JSONObject(bytes.toString("UTF-8"));
     if(status!=200)message=json.optString("error","Consulta indisponível.");
     else{
      message="Estimativas do Google Routes · tarifa sem tag\n\n"+
       googleLeg("Ida",json.getJSONObject("outbound"))+"\n\n"+
       googleLeg("Volta",json.getJSONObject("inbound"))+
       "\n\nValores sujeitos à confirmação oficial. A API não discrimina cada praça nesta resposta.";
      success=true;
     }
    }
   }catch(Exception e){message="Servidor local indisponível. Inicie o servidor Google Routes e configure o encaminhamento USB na porta 8766. Nenhum valor foi confirmado.";}
   finally{if(connection!=null)connection.disconnect();}
   final String result=message;final boolean ok=success;
   runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();
    var resultDialog=new AlertDialog.Builder(this).setTitle("Google Routes").setMessage(result).setPositiveButton("Fechar",null);
    if(ok)resultDialog.setNeutralButton("Abrir rota no Google Maps",(d,w)->chooseGoogleMapsLeg(origin,destination));
    resultDialog.show();
   });
  }).start();
 }
 private String googleLeg(String label,org.json.JSONObject leg)throws org.json.JSONException{
  String distance=String.format(Locale.forLanguageTag("pt-BR"),"%.1f km",leg.optDouble("distanceMeters",0)/1000.0);
  String duration=leg.optString("duration","não informada");
  if(duration.endsWith("s"))try{duration=String.format(Locale.ROOT,"%.0f min",Double.parseDouble(duration.substring(0,duration.length()-1))/60);}catch(NumberFormatException ignored){}
  String status=leg.optString("tollStatus");String price="sem indicação de pedágio na resposta";
  if(status.equals("unknown"))price="pedágio indicado, valor desconhecido";
  if(status.equals("estimated")){
   var amounts=leg.getJSONArray("prices");var values=new ArrayList<String>();
   for(int i=0;i<amounts.length();i++){
    var item=amounts.getJSONObject(i);
    var value=new java.math.BigDecimal(item.optString("units","0")).add(java.math.BigDecimal.valueOf(item.optLong("nanos",0),9));
    values.add(item.optString("currency")+" "+value.setScale(2,java.math.RoundingMode.HALF_UP).toPlainString());
   }
   price=String.join(" + ",values);
  }
  return label+" · "+distance+" · "+duration+"\nPedágio estimado: "+price;
 }
 private void jurisdictionMenu(){
  new AlertDialog.Builder(this).setTitle("Pesquisa de jurisdição")
   .setMessage("Pesquisa rodovia, UF e km em fontes governamentais. A busca online usa o servidor configurado e pode ser aplicada às rotas.")
   .setPositiveButton("Pesquisar trecho",(d,w)->jurisdictionForm())
   .setNeutralButton("Configurar busca",(d,w)->jurisdictionSettings())
   .setNegativeButton("Fechar",null).show();
 }
 private void jurisdictionSettings(){
  EditText endpoint=new EditText(this);endpoint.setSingleLine();endpoint.setHint("https://seu-servidor");
  endpoint.setText(JurisdictionResearch.endpoint(this));
  new AlertDialog.Builder(this).setTitle("Servidor de busca")
   .setMessage("Informe a base HTTPS do SearXNG com JSON habilitado. Rodovia, UF, km e ano serão enviados ao servidor. Salvar habilita a pesquisa nas rotas. Campo vazio desabilita.")
   .setView(endpoint).setNegativeButton("Cancelar",null).setPositiveButton("Salvar",(d,w)->{
    try{JurisdictionResearch.configure(this,endpoint.getText().toString());Toast.makeText(this,"Configuração salva.",Toast.LENGTH_SHORT).show();}
    catch(RuntimeException e){Toast.makeText(this,"Endereço inválido. Use HTTPS ou loopback USB.",Toast.LENGTH_LONG).show();}
   }).show();
 }
 private void jurisdictionForm(){
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);
  EditText road=new EditText(this),uf=new EditText(this),km=new EditText(this),date=new EditText(this);
  road.setSingleLine();road.setHint("Rodovia · ex. BR-116");
  uf.setSingleLine();uf.setHint("UF · ex. SP");
  km.setSingleLine();km.setHint("Km · ex. 123,5");
  km.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  date.setSingleLine();date.setText(LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).toString());
  for(EditText field:List.of(road,uf,km,date))form.addView(field);
  var dialog=new AlertDialog.Builder(this).setTitle("Pesquisar trecho").setView(form)
   .setNegativeButton("Cancelar",null).setPositiveButton("Pesquisar",null).create();
  dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   br.com.pontopedagio.core.JurisdictionDiscovery.Segment segment;
   try{
    int meters=new java.math.BigDecimal(km.getText().toString().replace(',','.')).movePointRight(3).intValueExact();
    segment=new br.com.pontopedagio.core.JurisdictionDiscovery.Segment(road.getText().toString(),uf.getText().toString(),meters,
     LocalDate.parse(date.getText().toString()));
   }catch(RuntimeException e){Toast.makeText(this,"Confira rodovia, UF, km e data AAAA-MM-DD.",Toast.LENGTH_LONG).show();return;}
   dialog.dismiss();
   var progress=new android.app.ProgressDialog(this);progress.setMessage("Consultando fontes oficiais…");progress.show();
   new Thread(()->{
    String result;
    try{result=JurisdictionResearch.describe(JurisdictionResearch.run(this,segment,5,12));}
    catch(RuntimeException e){result="Pesquisa indisponível. Confira a configuração do servidor.";}
    final String message=result;runOnUiThread(()->{
     if(isFinishing()||isDestroyed())return;
     progress.dismiss();new AlertDialog.Builder(this).setTitle("Resultado da pesquisa")
      .setMessage(message).setPositiveButton("Fechar",null).show();
    });
   }).start();
  }));dialog.show();
 }
 private void routeSettings(){
  var prefs=getSharedPreferences("routing",MODE_PRIVATE);
  LinearLayout inputs=new LinearLayout(this);inputs.setOrientation(LinearLayout.VERTICAL);
  EditText geo=new EditText(this),router=new EditText(this);geo.setHint("Geocodificador HTTPS autorizado");router.setHint("Roteador OSRM HTTPS autorizado");geo.setText(prefs.getString("geo",BuildConfig.MAP_GEOCODER));router.setText(prefs.getString("router",BuildConfig.MAP_ROUTER));inputs.addView(geo);inputs.addView(router);
  new AlertDialog.Builder(this).setTitle("Serviços de mapas").setMessage("Configure seu servidor HTTPS ou use o servidor local via USB. Serão enviados endereços e coordenadas, nunca extrato ou placa.").setView(inputs)
   .setNeutralButton("Preencher USB",(d,w)->routeLocalSettings()).setNegativeButton("Cancelar",null).setPositiveButton("Autorizar e salvar",(d,w)->{
   try{var g=java.net.URI.create(geo.getText().toString().strip());var r=java.net.URI.create(router.getText().toString().strip());
    br.com.pontopedagio.core.GeocodingClient.request(g,new br.com.pontopedagio.core.GeocodingClient.Query("Rua A 1","Teste","SP"));
    br.com.pontopedagio.core.OpenRouting.request(r,new br.com.pontopedagio.core.GeoRouteMatcher.Coordinate(-23,-46),new br.com.pontopedagio.core.GeoRouteMatcher.Coordinate(-22,-45));
    prefs.edit().putString("geo",g.toString()).putString("router",r.toString()).apply();show();
   }catch(RuntimeException e){Toast.makeText(this,"Endereços HTTPS inválidos.",Toast.LENGTH_LONG).show();}
  }).show();
 }
 private void routeLocalSettings(){
  getSharedPreferences("routing",MODE_PRIVATE).edit().putString("geo","http://127.0.0.1:8765")
   .putString("router","http://127.0.0.1:8765").apply();
  Toast.makeText(this,"Servidor local configurado. Conecte por USB e habilite o encaminhamento.",Toast.LENGTH_LONG).show();
 }
 private boolean hasMapServices(){
  var prefs=getSharedPreferences("routing",MODE_PRIVATE);
  return !prefs.getString("geo",BuildConfig.MAP_GEOCODER).isBlank()&&!prefs.getString("router",BuildConfig.MAP_ROUTER).isBlank();
 }
 private void discoverRoutes(){
  var prefs=getSharedPreferences("routing",MODE_PRIVATE);
  if(!hasMapServices()){new AlertDialog.Builder(this).setMessage("Pesquisa de mapas indisponível nesta instalação. Seu atendimento fica salvo. Você pode complementar com extrato ou tentar novamente quando o serviço estiver disponível.").setPositiveButton("Entendi",null).show();return;}
  final Intake owner=intake;final var request=owner.beginRouteResearch();
  final var providers=new br.com.pontopedagio.core.RouteDiscovery.Providers(java.net.URI.create(prefs.getString("geo",BuildConfig.MAP_GEOCODER)),java.net.URI.create(prefs.getString("router",BuildConfig.MAP_ROUTER)),true);
  var progress=new android.app.ProgressDialog(this);progress.setMessage("Pesquisando alternativas de percurso…");progress.setCancelable(false);progress.show();
  new Thread(()->{
   br.com.pontopedagio.core.RouteWorkflow.RoundTrip result;
   try{result=br.com.pontopedagio.core.RouteDiscovery.search(owner,request,providers,br.com.pontopedagio.core.RoutingClient::https);}
   catch(RuntimeException ex){var p=new br.com.pontopedagio.core.RouteWorkflow.Outcome(request.revision(),br.com.pontopedagio.core.RouteWorkflow.Status.ROUTE_PENDING,List.of(),"Pesquisa indisponível");result=new br.com.pontopedagio.core.RouteWorkflow.RoundTrip(p,p);}
   final var found=result;
   runOnUiThread(()->{if(isDestroyed()||isFinishing())return;progress.dismiss();if(owner!=intake||!owner.acceptRoundTrip(request,found))return;show();

   });
  }).start();
 }
 private void routePanel(){
  button("Pesquisar alternativas de percurso",this::discoverRoutes);
  if(!hasMapServices())label("Pesquisa de mapas aguarda ativação técnica; não é necessário configurar durante o atendimento.",14,Color.DKGRAY);
  intake.routeResearch().ifPresent(result->{label("Ida: "+result.message(),15,navy);int n=0;
   for(var geometry:result.alternatives()){final int index=n++;button(String.format(new Locale("pt","BR"),"Ida %d — %.1f km · %.0f min",index+1,geometry.distanceMeters()/1000,geometry.durationSeconds()/60),()->{intake.chooseRouteHypothesis(index);show();});}
  });
  if(intake.value(Nexus.Field.RETURN).equals("Dirigindo"))intake.returnResearch().ifPresent(result->{label("Retorno: "+result.message(),15,navy);int n=0;for(var g:result.alternatives()){final int index=n++;button(String.format(new Locale("pt","BR"),"Retorno %d — %.1f km · %.0f min",index+1,g.distanceMeters()/1000,g.durationSeconds()/60),()->{intake.chooseReturnHypothesis(index);show();});}});
  if(intake.chosenRouteHypothesis().isPresent()){label("Ida selecionada para investigação.",14,navy);if(intake.chosenReturnHypothesis().isPresent()){
   label("Retorno selecionado para investigação.",14,navy);
   button("Ver pedágios e valores de ida e volta",()->showTollRoute(intake.value(Nexus.Field.ORIGIN),intake.value(Nexus.Field.DESTINATION),
    LocalDate.parse(intake.value(Nexus.Field.DATE)),intake.chosenRouteHypothesis().orElseThrow(),intake.chosenReturnHypothesis().orElseThrow()));
  }button("Investigar pedágios das rotas selecionadas",this::investigateRouteCandidates);}
 }
 private void investigateRouteCandidates(){
  final Intake owner=intake;final long revision=owner.revision();final var ida=owner.chosenRouteHypothesis();final var volta=owner.chosenReturnHypothesis();final java.time.LocalDate day;try{day=java.time.LocalDate.parse(owner.value(Nexus.Field.DATE));}catch(RuntimeException e){Toast.makeText(this,"Confirme a data da viagem.",Toast.LENGTH_LONG).show();return;}
  if(ida.isEmpty())return;
  final var records=owner.selectedPassages().stream().map(br.com.pontopedagio.core.StatementReview.Candidate::transaction).collect(java.util.stream.Collectors.toList());
  var progress=new android.app.ProgressDialog(this);progress.setMessage("Investigando praças e fontes oficiais…");progress.setCancelable(false);progress.show();
  new Thread(()->{String message;try{
   var national=new NationalCatalogRepository(this).load();
   if(national.tolls().isEmpty())throw new java.io.IOException("Catálogo local indisponível");
   var routeCatalog=br.com.pontopedagio.core.NationalTollCatalog.toPlazaCatalog(national);
   var engine=br.com.pontopedagio.core.RouteInvestigation.investigateEngine(ida.get(),volta.orElse(null),day,national,br.com.pontopedagio.core.StatementInvestigation.PUBLIC,br.com.pontopedagio.core.SourceDiscovery::fetchTariff);
   var result=engine.research();
   StringBuilder out=new StringBuilder("Conferência iniciada pelas passagens do motor Ponto Rota.\n");
   for(var leg:engine.conference().legs()){
    out.append("\n").append(leg.label()).append("\n");
    out.append("Conferências independentes pendentes: ").append(leg.researchTasks().size()).append("\n");
    for(var row:leg.rows()){
     if(out.length()>12000)break;
     var t=row.toll();out.append(t.name()).append(" — ").append(t.road()).append("/").append(t.uf())
      .append(" km ").append(t.kmMeters()/1000.0).append(" · ").append(row.status()).append(" · ").append(row.reason());
     if(row.amount()!=null)out.append(String.format(new Locale("pt","BR")," · R$ %.2f",row.amount()));
     if(!t.sourceUrl().isBlank())out.append("\nFonte do cadastro: ").append(t.sourceUrl());
     out.append("\n");
    }
    for(String blocker:leg.blockers())if(out.length()<12000)out.append("Pendência: ").append(blocker).append("\n");
   }
   if(!records.isEmpty()){
    var hints=br.com.pontopedagio.core.RouteStatementHints.inspect(records,result.legs(),routeCatalog);
    long candidates=hints.hints().stream().filter(h->h.status()==br.com.pontopedagio.core.RouteStatementHints.Status.CORRIDOR_CANDIDATE).count();
    out.append("\nExtrato: ").append(candidates).append(" de ").append(records.size()).append(" registros com posição candidata única no corredor. Sequência ").append(hints.sequenceCompatible()?"compatível":"pendente").append(". Nenhuma associação alterada.\n");
   }
   var dates=new java.util.TreeSet<java.time.LocalDate>();dates.add(day);for(var t:records)dates.add(t.time().toLocalDate());
   var sources=new br.com.pontopedagio.core.StatementInvestigation.Result(List.of(),result.sources());
   var history=br.com.pontopedagio.core.TariffHistory.discoverDates(sources,dates,new br.com.pontopedagio.core.TariffHistory.Provider(){
    public br.com.pontopedagio.core.SourceDiscovery.Page revisions(br.com.pontopedagio.core.SourceDiscovery.Link link)throws java.io.IOException{return br.com.pontopedagio.core.SourceDiscovery.fetchRevisions(link);}
    public br.com.pontopedagio.core.SourceDiscovery.Page year(br.com.pontopedagio.core.SourceDiscovery.HistoryLink link)throws java.io.IOException{return br.com.pontopedagio.core.SourceDiscovery.fetchHistoryYear(link);}
   });
   for(var h:history){if(out.length()>16000)break;out.append("\nHistórico: ").append(h.reason());for(var doc:h.documents()){if(out.length()>16000)break;out.append("\n").append(doc.label()).append(" — ").append(doc.url());}}
   var ufs=new java.util.LinkedHashSet<String>();for(var leg:engine.conference().legs())for(var row:leg.rows())ufs.add(row.toll().uf());
   int ufBudget=3;for(String uf:ufs){if(ufBudget--<=0||out.length()>16000)break;for(var f:br.com.pontopedagio.core.StateResearch.crawl(uf,br.com.pontopedagio.core.StateResearch::https,2)){out.append("\nFonte estadual ").append(uf).append(": ").append(f.status());for(var uri:f.candidates()){if(out.length()>16000)break;out.append("\n").append(uri);}}}
   out.append("\nFontes descobertas: ").append(result.sources().size()).append("; tabelas consultadas: ").append(result.tariffs().size()).append(". Tabelas candidatas exigem revisão de praça, sentido, categoria e vigência.");message=out.toString();
  }catch(Exception e){message="Pesquisa indisponível; nenhuma despesa presumida.";}
  final String result=message;runOnUiThread(()->{if(isDestroyed()||isFinishing())return;progress.dismiss();if(owner!=intake||revision!=owner.revision()||!ida.equals(owner.chosenRouteHypothesis())||!volta.equals(owner.chosenReturnHypothesis()))return;new AlertDialog.Builder(this).setTitle("Pesquisa de pedágios").setMessage(result).setPositiveButton("Fechar",null).show();});}).start();

 }
 private void show(){
  persist();
  LinearLayout shell=new LinearLayout(this);shell.setOrientation(LinearLayout.VERTICAL);shell.setBackgroundColor(0xfff5f7fa);
  androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(),false);androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(shell,(v,insets)->{var bars=insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars()|androidx.core.view.WindowInsetsCompat.Type.displayCutout());var ime=insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime());v.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));return insets;});
  getWindow().setStatusBarColor(Color.WHITE);getWindow().setNavigationBarColor(Color.WHITE);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  LinearLayout header=new LinearLayout(this);header.setGravity(android.view.Gravity.CENTER_VERTICAL);header.setPadding(dp(20),dp(8),dp(12),dp(8));header.setBackgroundColor(Color.WHITE);
  TextView brand=new TextView(this);brand.setText("Ponto Pedágio");brand.setTextColor(navy);brand.setTextSize(22);brand.setTypeface(null,android.graphics.Typeface.BOLD);header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
  Button more=new Button(this);more.setText("⋮");more.setTextSize(24);more.setContentDescription("Menu de atendimentos e configurações");more.setTextColor(navy);more.setBackground(rounded(Color.WHITE,0));more.setOnClickListener(v->menu());header.addView(more,new LinearLayout.LayoutParams(dp(48),dp(48)));shell.addView(header);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(22),dp(20),dp(24));scroll.addView(root);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(shell);shell.requestApplyInsets();
  if(storageBlocked){label("Rascunho indisponível. Abra outro atendimento salvo ou inicie um novo.",16,navy);return;}
  Nexus.Next n=intake.next();
  if(intake.value(Nexus.Field.DEPARTURE).startsWith("~"))label("Saída estimada: "+intake.value(Nexus.Field.DEPARTURE).substring(1),14,navy);
  if(intake.estimatedStay()){
   label("Permanência estimada: 30 minutos",14,navy);
   button("Ajustar permanência",()->{
    EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_NUMBER);e.setText("30");
    new AlertDialog.Builder(this).setTitle("Permanência em minutos").setView(e).setNegativeButton("Cancelar",null).setPositiveButton("Salvar",(d,w)->answer(Nexus.Field.STAY,e.getText().toString())).show();
   });
  }
  if(n.status()==Nexus.Status.READY){showApprovedReport();button("Rever última resposta",this::back);return;}
  if(n.status()==Nexus.Status.PREVIEW){showReport();button("Rever última resposta",this::back);return;}
  if(n.status()!=Nexus.Status.QUESTION){label(n.status()==Nexus.Status.PROCESS?"Processamento pendente":"Dados pendentes",22,navy);label(n.message(),16,Color.DKGRAY);
   label("Vamos conferir as passagens e as tarifas antes de emitir o PDF.",14,Color.DKGRAY);
   if(!statementText.isEmpty())showReview();
   if(n.message().startsWith("Pesquisar")){offerPonteEvidence();investigateSelectedStatement();showDutraPilot();consultNationalCatalog();discoverConcessionSources();consultPublicSources();}
   if(intake.value(Nexus.Field.DOCUMENT).equals("Não tenho")&&!intake.value(Nexus.Field.ORIGIN).isBlank()&&!intake.value(Nexus.Field.DESTINATION).isBlank())routePanel();
   if(n.status()==Nexus.Status.WAITING&&intake.recovery().isEmpty()&&intake.value(Nexus.Field.DOCUMENT).equals("Não tenho"))label("Se não conseguir confirmar o percurso, envie um extrato ou comprovante. Sem evidência suficiente o relatório permanece pendente.",15,navy);
   showRecovery();button("Rever última resposta",this::back);return;}
  Nexus.Field f=n.question().field();label(n.question().prompt(),22,navy);
  switch(f){
   case APPOINTMENT -> {label("Cole a mensagem recebida da assistência. Confira os dados identificados antes de continuar.",15,Color.DKGRAY);input(f,"Mensagem de acionamento",pendingShare,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);}
   case REVIEW -> {extractedSummary();if(!batchPlateHints.isEmpty())label("Placas candidatas dos anexos (confira e complemente o chamado): "+String.join(", ",batchPlateHints),15,navy);button("Confirmar dados",()->answer(f,"Confirmar dados"));button("Corrigir ou complementar mensagem",()->{pendingShare=intake.value(Nexus.Field.APPOINTMENT);back();});}
   case COMPANY,ASSISTANCE,ORIGIN,DESTINATION -> {input(f,n.question().prompt(),"",InputType.TYPE_CLASS_TEXT);button("Não sei / não consta",()->unknown(f));}
   case CATEGORY -> {for(String opt:n.question().options())button(opt,()->{if(opt.equals("Não sei"))unknown(f);else answer(f,opt);});}
   case DATE -> {if(!statementText.isEmpty())Intake.dateSuggestion(imported()).ifPresent(d->button("Confirmar data sugerida pelo extrato: "+d,()->answer(f,d)));Extractor.appointment(intake.value(Nexus.Field.APPOINTMENT)).field(Extractor.Field.DATE).value().ifPresent(d->button("Confirmar data identificada: "+d,()->answer(f,d)));button("Hoje",()->date(LocalDate.now()));button("Ontem",()->date(LocalDate.now().minusDays(1)));input(f,"DD/MM/AAAA","",InputType.TYPE_CLASS_DATETIME|InputType.TYPE_DATETIME_VARIATION_DATE);button("Não lembro",()->unknown(f));}
   case DOCUMENT -> {button("Tenho extrato completo",()->documentOptions("Completo"));button("Tenho parte do extrato",()->documentOptions("Parcial"));button("Não possuo extrato",()->answer(f,"Não tenho"));}
   case RETURN -> {for(String opt:n.question().options())button(opt,()->{if(opt.equals("Não lembro"))unknown(f);else answer(f,opt);});}
   case STAY -> {for(int min:new int[]{15,30,45,60})button(min+" minutos",()->answer(f,Integer.toString(min)));input(f,"Outro período em minutos","",InputType.TYPE_CLASS_NUMBER);button("Não lembro",()->unknown(f));}
   case DEPARTURE,RETURN_TIME -> {label("Se aproximado, escreva ~ antes da hora. Ex.: ~01:45.",14,Color.DKGRAY);input(f,"HH:mm","",InputType.TYPE_CLASS_TEXT);button("Não lembro",()->unknown(f));}
   case VEHICLE -> {if(!statementText.isEmpty()){var vehicles=new java.util.LinkedHashSet<String>();for(var t:imported().transactions())if(!t.plate().isBlank()&&!t.vehicle().isBlank())vehicles.add(t.vehicle()+" — "+t.plate());for(String v:vehicles)button("Confirmar "+v,()->answer(f,v));}input(f,"Modelo e placa","",InputType.TYPE_CLASS_TEXT);button("Não sei",()->unknown(f));}
   case ROUTE,RETURN_ROUTE -> {routePanel();if(f==Nexus.Field.RETURN_ROUTE)button("Mesmo percurso",()->answer(f,intake.value(Nexus.Field.ROUTE)));input(f,"Rodovias ou caminho lembrado","",InputType.TYPE_CLASS_TEXT);button("Não lembro / pesquisar alternativas",()->{unknown(f);if(hasMapServices())discoverRoutes();});}
   default -> label("Aguardando dados verificados.",16,Color.DKGRAY);
  }
  if(!fields.isEmpty())button("Voltar / corrigir última resposta",this::back);
  label("Não utilize enquanto estiver dirigindo.",12,Color.GRAY);
 }
 private void date(LocalDate d){answer(Nexus.Field.DATE,d.format(DateTimeFormatter.ofPattern("dd/MM/uuuu")));}
 private void back(){String replacement=intake.value(Nexus.Field.DOCUMENT);pendingField="";pendingValue="";selected.clear();confirmedKinds.clear();reviewed=false;if(fields.isEmpty())return;int end=fields.size()-1;fields.remove(end);answers.remove(end);intake=new Intake();for(int j=0;j<fields.size();j++){Nexus.Field f=Nexus.Field.valueOf(fields.get(j));if(answers.get(j).equals("~unknown"))intake.unknown(f);else intake.answer(f,answers.get(j));}if(!fields.contains("DOCUMENT")){documentUri="";}else if(!replacement.isBlank()&&!replacement.equals("Não tenho")&&!replacement.equals(intake.value(Nexus.Field.DOCUMENT))){intake.supplementDocument(replacement);}show();}
}
