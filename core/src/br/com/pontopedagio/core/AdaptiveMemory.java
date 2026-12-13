package br.com.pontopedagio.core;
import java.io.IOException;
import java.nio.file.Path;
import java.net.URI;
import java.util.*;
/** Bounded, private device-local learning of structural patterns and public source outcomes only. */
public final class AdaptiveMemory {
 private static final String ID="00000000-0000-0000-0000-000000000039";
 private static final Object LOCK=new Object();
 private final DraftStore store;
 public AdaptiveMemory(Path root){store=new DraftStore(root);}
 public enum Pattern { STATEMENT_TAB,STATEMENT_SEMICOLON,STATEMENT_LEGACY,APPOINTMENT_BLOCK,APPOINTMENT_LABEL,APPOINTMENT_OTHER,GEO_CANDIDATE,GEO_AMBIGUOUS,GEO_GENERIC,GEO_NOT_FOUND,GEO_CONFLICT,AUDIT_DUPLICATE,AUDIT_COVERAGE,AUDIT_GEOGRAPHY,AUDIT_TARIFF,AUDIT_OTHER }
 public record Score(int success,int failure){public int rank(){return success-failure*2;}public boolean suspended(){return failure>=2&&failure>=success;}}
 private Map<String,List<String>> read()throws IOException{return store.list().isEmpty()?new HashMap<>():new HashMap<>(store.load(ID).lists());}
 private static Score score(Map<String,List<String>> data,String key){var row=data.get(key);if(row==null)return new Score(0,0);return new Score(Integer.parseInt(row.get(0)),Integer.parseInt(row.get(1)));}
 private void record(String key,boolean success)throws IOException{synchronized(LOCK){var data=read();if(!data.containsKey(key)&&data.size()>=95)return;var old=score(data,key);int a=old.success(),b=old.failure();if(a+b>=100){a/=2;b/=2;}data.put(key,List.of(Integer.toString(a+(success?1:0)),Integer.toString(b+(success?0:1))));store.save(ID,new DraftStore.Snapshot(Map.of("schema","adaptive-v1"),data));}}
 private Score get(String key){synchronized(LOCK){try{return score(read(),key);}catch(IOException|RuntimeException e){return new Score(0,0);}}}
 public Score score(Pattern pattern){return get(pattern.name());}
 public void observe(Pattern pattern,boolean ok){try{record(pattern.name(),ok);}catch(IOException|RuntimeException ignored){}}
 private static String sourceKey(URI uri){if(!SourceDiscovery.allowed(uri)||!uri.getPath().matches(java.util.regex.Pattern.quote(URI.create(SourceDiscovery.DIRECTORY).getPath())+"/[A-Za-z0-9_-]+/?"))throw new IllegalArgumentException("Fonte não elegível");return "source:"+uri.toString().replaceFirst("/$","");}
 public void sourceOutcome(URI uri,boolean ok){try{record(sourceKey(uri),ok);}catch(IOException|RuntimeException ignored){}}
 public int sourceRank(URI uri){try{var s=get(sourceKey(uri));return s.suspended()?-100:s.rank();}catch(RuntimeException e){return 0;}}
 public void statement(Extractor.Statement s){var p=StatementLayout.pattern(s.original());observe(p,!s.transactions().isEmpty()&&s.unresolvedLines().isEmpty());}
 public void appointment(Extractor.Appointment a){var p=a.original().contains("*ATENDIMENTO*")?Pattern.APPOINTMENT_BLOCK:a.original().contains(":")?Pattern.APPOINTMENT_LABEL:Pattern.APPOINTMENT_OTHER;observe(p,a.field(Extractor.Field.ASSISTANCE).status()==Extractor.Status.EXTRACTED&&a.field(Extractor.Field.ORIGIN).status()==Extractor.Status.EXTRACTED&&a.field(Extractor.Field.DESTINATION).status()==Extractor.Status.EXTRACTED);}
 public void geography(StatementGeography.Result r){observe(Pattern.valueOf("GEO_"+r.status().name()),true);}
 public void audit(StatementAudit.Result result){for(var issue:result.issues()){Pattern p=issue.contains("duplicidade")?Pattern.AUDIT_DUPLICATE:issue.contains("Cobertura")?Pattern.AUDIT_COVERAGE:issue.contains("geográfica")?Pattern.AUDIT_GEOGRAPHY:issue.contains("tarifa")?Pattern.AUDIT_TARIFF:Pattern.AUDIT_OTHER;observe(p,true);}}
 /** Learned ordering only: all candidates remain eligible, no validation is bypassed. */
 public List<SourceDiscovery.Link> prioritize(List<SourceDiscovery.Link> links){var out=new ArrayList<>(links);out.sort(Comparator.comparingInt((SourceDiscovery.Link l)->sourceRank(l.url())).reversed());return List.copyOf(out);}
}
