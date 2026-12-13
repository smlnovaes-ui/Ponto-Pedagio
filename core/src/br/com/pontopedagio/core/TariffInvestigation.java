package br.com.pontopedagio.core;
import java.util.*;
import java.io.IOException;
import java.net.URI;
public final class TariffInvestigation {
 private TariffInvestigation(){}
 public interface Provider {SourceDiscovery.Page tariff(SourceDiscovery.Link link)throws IOException;}
 public record Finding(SourceDiscovery.Link link,List<DynamicTariffReader.Candidate> candidates,String reason){public Finding{candidates=List.copyOf(candidates);}}
 public static List<Finding> investigate(StatementInvestigation.Result result,Provider provider){
  var out=new ArrayList<Finding>();var seen=new HashSet<URI>();int requests=0; int[] transportBudget={8};
  for(var d:result.discoveries())if(d.status()==StatementInvestigation.Status.DISCOVERED)
   for(var link:d.sources())if(link.kind()==SourceDiscovery.Kind.TARIFF&&seen.add(link.url())){
    if(requests>=8){out.add(new Finding(link,List.of(),"Limite de consultas"));continue;}
    requests++;
    try{var parsed=DynamicTariffReader.parse(link,SpecialistLoops.tariff(link,l->{if(transportBudget[0]<=0)throw new IOException("Limite de consultas");transportBudget[0]--;return provider.tariff(l);}));out.add(new Finding(link,parsed.candidates(),String.join("; ",parsed.warnings())));}
    catch(IOException|RuntimeException e){out.add(new Finding(link,List.of(),"Fonte indisponível ou formato não reconhecido"));}
   }
  return List.copyOf(out);
 }
}
