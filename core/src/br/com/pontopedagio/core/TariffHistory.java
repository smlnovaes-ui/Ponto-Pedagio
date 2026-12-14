package br.com.pontopedagio.core;
import java.util.*;
import java.time.*;
import java.io.IOException;
/** Historical research uses each passage date; act documents remain candidates until reviewed. */
public final class TariffHistory {
 private TariffHistory(){}
 public record Target(String id,Cartografo.Crossing crossing,LocalDateTime occurredAt,String category){}
 public record Checked(Target target,Pesquisador.Decision decision){}
 public static List<Checked> validate(List<Target> targets,List<Pesquisador.Evidence> evidence){
  var ids=new HashSet<String>();var out=new ArrayList<Checked>();
  for(var t:targets){if(t.id()==null||t.id().isBlank()||!ids.add(t.id()))throw new IllegalArgumentException("Passagem repetida ou inválida");out.add(new Checked(t,Pesquisador.validate(t.crossing(),t.category(),t.occurredAt().toLocalDate(),evidence)));}
  return List.copyOf(out);
 }
 public static Set<Integer> researchYears(Collection<LocalDate> dates){
  var years=new TreeSet<Integer>();for(var d:dates){years.add(d.getYear());years.add(d.getYear()-1);}return Collections.unmodifiableSet(years);
 }
 public interface Provider{SourceDiscovery.Page revisions(SourceDiscovery.Link link)throws IOException;SourceDiscovery.Page year(SourceDiscovery.HistoryLink link)throws IOException;}
 public record Finding(SourceDiscovery.Link source,List<SourceDiscovery.HistoryLink> documents,String reason){public Finding{documents=List.copyOf(documents);}}
 public static List<Finding> discover(StatementInvestigation.Result result,List<Extractor.Transaction> transactions,Provider provider){
  if(transactions.isEmpty())return List.of();
  return discoverDates(result,transactions.stream().map(t->t.time().toLocalDate()).collect(java.util.stream.Collectors.toList()),provider);
 }
 public static List<Finding> discoverDates(StatementInvestigation.Result result,Collection<LocalDate> dates,Provider provider){
  if(dates.isEmpty())return List.of();var years=researchYears(dates);
  var findings=new ArrayList<Finding>();var seen=new HashSet<java.net.URI>();int budget=8;
  for(var d:result.discoveries())if(d.status()==StatementInvestigation.Status.DISCOVERED)for(var link:d.sources())if(link.kind()==SourceDiscovery.Kind.REVISIONS&&seen.add(link.url())){
   if(budget<=0){findings.add(new Finding(link,List.of(),"Limite de pesquisa"));continue;}budget--;
   var docs=new LinkedHashMap<java.net.URI,SourceDiscovery.HistoryLink>();boolean partial=false;
   try{var p=provider.revisions(link);if(!p.url().equals(link.url()))throw new IllegalArgumentException("Fonte incompatível");
    for(var h:SourceDiscovery.history(p,years)){
     if(h.document()){docs.putIfAbsent(h.url(),h);continue;}
     if(budget<=0){partial=true;continue;}budget--;
     try{var y=provider.year(h);if(!y.url().equals(h.url()))throw new IllegalArgumentException("Fonte incompatível");for(var a:SourceDiscovery.history(y,Set.of()))if(a.document())docs.putIfAbsent(a.url(),a);}
     catch(IOException|RuntimeException e){partial=true;}
    }
    findings.add(new Finding(link,new ArrayList<>(docs.values()),partial?"Pesquisa parcial; atos e vigência pendentes":"Atos candidatos; ano da pasta não prova vigência"));
   }catch(IOException|RuntimeException e){findings.add(new Finding(link,List.of(),"Fonte histórica indisponível"));}
  }
  return List.copyOf(findings);
 }
}
