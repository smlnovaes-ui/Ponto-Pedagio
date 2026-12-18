package br.com.pontopedagio.core;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

/** Reviewed audit and route-test attestations bundled with the app. Never created from OCR. */
public final class FundamentalProofLedger {
 private FundamentalProofLedger(){}
 public static final String HEADER="tipo\tid\tfingerprint\tde\tate\tprodutor\trevisor\treferencia\tsha256\tcaso";
 public record Proof(FundamentalBase.Dimension dimension,String id,String fingerprint,LocalDate from,LocalDate through,
                     String producer,String reviewer,URI source,String sha256,String caseId){
  public Proof{
   if(dimension==null||!Set.of(FundamentalBase.Dimension.GEOGRAPHY,FundamentalBase.Dimension.ROAD,
      FundamentalBase.Dimension.CALCULATION,FundamentalBase.Dimension.AUDIT,FundamentalBase.Dimension.TESTS).contains(dimension)||
      id==null||id.isBlank()||fingerprint==null||!fingerprint.matches("[0-9a-f]{64}")||
      from==null||through==null||through.isBefore(from)||producer==null||producer.isBlank()||
      reviewer==null||reviewer.isBlank()||producer.equalsIgnoreCase(reviewer)||
      source==null||!trusted(source)||sha256==null||!sha256.matches("[0-9a-f]{64}")||
      caseId==null||caseId.isBlank())throw new IllegalArgumentException("Prova inválida");
  }
 }
 private static boolean trusted(URI u){
  if(u.getUserInfo()!=null||u.getPort()!=-1||u.getFragment()!=null)return false;
  return "github.com".equals(u.getHost())&&"https".equals(u.getScheme())&&u.getQuery()==null&&
   u.getPath()!=null&&u.getPath().matches("/smlnovaes-ui/Ponto-Pedagio/blob/[0-9a-f]{40}/[A-Za-z0-9_./-]+")&&
   !u.getPath().contains("..")&&!u.getPath().contains("//");
 }
 public static String fingerprint(NationalTollCatalog.Toll original,LocalDate day){
  var t=original.at(day);
  String data=String.join("\n",t.id(),t.concession(),t.road(),t.uf(),Integer.toString(t.kmMeters()),t.name(),t.municipality(),
   t.latitude(),t.longitude(),t.direction(),t.type(),t.status(),t.regulator(),String.valueOf(t.validFrom()),
   String.valueOf(t.validTo()),t.sourceKind().name(),t.sourceUrl(),new TreeMap<>(t.tariffs()).toString());
  return TariffSourceMonitor.digest(data.getBytes(StandardCharsets.UTF_8));
 }
 /** The TSV is a reviewed repository asset. Invalid or conflicting rows reject the entire file. */
 public static List<Proof> parse(String tsv){
  if(tsv==null||tsv.length()>500000)throw new IllegalArgumentException("Registro inválido");
  String[] lines=tsv.split("\\R");if(lines.length==0||!lines[0].equals(HEADER))throw new IllegalArgumentException("Cabeçalho inválido");
  var out=new ArrayList<Proof>();var keys=new HashSet<String>();
  for(int i=1;i<lines.length;i++)if(!lines[i].isBlank()){
   var a=lines[i].split("\t",-1);if(a.length!=10)throw new IllegalArgumentException("Linha inválida");
   var p=new Proof(FundamentalBase.Dimension.valueOf(a[0]),a[1],a[2],LocalDate.parse(a[3]),LocalDate.parse(a[4]),
    a[5],a[6],URI.create(a[7]),a[8],a[9]);
   if(!keys.add(p.dimension()+"|"+p.id()+"|"+p.fingerprint()+"|"+p.from()))throw new IllegalArgumentException("Prova duplicada");
   out.add(p);
  }
  return List.copyOf(out);
 }
 public static Optional<Proof> find(List<Proof> proofs,FundamentalBase.Dimension dimension,
                                    NationalTollCatalog.Toll toll,LocalDate day){
  String fp=fingerprint(toll,day);
  var matches=proofs.stream().filter(p->p.dimension()==dimension&&p.id().equals(toll.id())&&
   p.fingerprint().equals(fp)&&!day.isBefore(p.from())&&!day.isAfter(p.through())).toList();
  return matches.size()==1?Optional.of(matches.get(0)):Optional.empty();
 }
}
