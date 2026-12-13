package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
/** Align ordered route hypotheses against statement transactions. Suggestions only, never proof. */
public final class SequentialAssociation {
 private SequentialAssociation(){}
 public enum Status { UNIQUE_CANDIDATE, AMBIGUOUS, NO_MATCH, LIMIT }
 public record Point(Cartografo.Plaza plaza,Cartografo.Direction direction,LocalDateTime earliest,LocalDateTime latest){
  public Point{Objects.requireNonNull(plaza);Objects.requireNonNull(direction);if(!plaza.charges(direction)||earliest!=null&&latest!=null&&latest.isBefore(earliest))throw new IllegalArgumentException("Ponto incompatível");}
 }
 public record Route(String id,List<Point> points){public Route{if(id==null||id.isBlank())throw new IllegalArgumentException("ID");points=List.copyOf(points);}}
 public record Pair(String transactionId,int pointIndex,Point point){}
 public record Alignment(String routeId,int cost,List<Pair> pairs,List<String> extraIds,List<Integer> missingPoints){
  public Alignment{pairs=List.copyOf(pairs);extraIds=List.copyOf(extraIds);missingPoints=List.copyOf(missingPoints);}
 }
 public record Result(Status status,List<Alignment> alternatives){public Result{alternatives=List.copyOf(alternatives);}}
 private record Path(int cost,List<Pair> pairs,List<String> extras,List<Integer> missing){}
 private static List<Path> offer(List<Path> current,Path candidate){
  var out=new ArrayList<>(current);if(!out.contains(candidate))out.add(candidate);
  out.sort(Comparator.comparingInt(Path::cost));
  return List.copyOf(out.subList(0,Math.min(2,out.size())));
 }
 private static <T> List<T> plus(List<T> list,T item){var a=new ArrayList<>(list);a.add(item);return List.copyOf(a);}
 private static boolean compatible(Extractor.Transaction t,Point p,StatementGeography.Result geo){
  if(t.kind()!=Extractor.Kind.PASSAGE||t.debitCents()<0)return false;
  if(p.earliest()!=null&&t.time().isBefore(p.earliest())||p.latest()!=null&&t.time().isAfter(p.latest()))return false;
  var h=StatementGeography.hints(t.description());
  if(StatementGeography.conflictingLabels(t.description())||h.roads().size()>1||h.states().size()>1||h.meters().size()>1)return false;
  if(!h.roads().isEmpty()&&!h.roads().contains(p.plaza().road())||!h.states().isEmpty()&&!h.states().contains(p.plaza().state())||!h.meters().isEmpty()&&!h.meters().contains(p.plaza().kmMeters()))return false;
  String municipality=StatementGeography.explicit(t.description(),"municipio"),concession=StatementGeography.explicit(t.description(),"concessionaria");
  if(!GeographicKnowledge.compatible(municipality,p.plaza().municipality(),p.plaza().state())||!concession.isEmpty()&&!concession.equals(StatementGeography.normalize(p.plaza().concession())))return false;
  String plaza=StatementGeography.explicit(t.description(),"praca(?: de pedagio)?");
  if(!plaza.isEmpty()&&!plaza.equals(StatementGeography.normalize(p.plaza().name())))return false;
  String d=StatementGeography.explicit(t.description(),"sentido");
  if(!d.isEmpty()&&!d.equals(p.direction().name().toLowerCase(Locale.ROOT)))return false;
  if(geo!=null){
   if(geo.status()==StatementGeography.Status.CONFLICT)return false;
   if(!geo.candidates().isEmpty()&&geo.candidates().stream().noneMatch(q->q.road().equals(p.plaza().road())&&q.uf().equals(p.plaza().state())&&q.kmMeters()==p.plaza().kmMeters()&&StatementGeography.normalize(StatementGeography.plazaName(q.name())).equals(StatementGeography.normalize(p.plaza().name()))))return false;
  }
  return true;
 }
 private static int matchCost(Extractor.Transaction t,Point p,StatementGeography.Result geo){
  // Values are deliberately not identity evidence. Unknown geography incurs a weak-match penalty.
  return geo!=null&&geo.status()==StatementGeography.Status.CANDIDATE&&geo.candidates().size()==1?0:1;
 }
 public static Result correlate(List<StatementReview.Candidate> records,List<Route> routes,Map<String,StatementGeography.Result> geography){
  if(records.size()>200||routes.size()>20||routes.stream().anyMatch(r->r.points().size()>60))return new Result(Status.LIMIT,List.of());
  var ids=new HashSet<String>();for(var c:records)if(!ids.add(c.transaction().id()))throw new IllegalArgumentException("ID duplicado");
  var routeIds=new HashSet<String>();for(var r:routes)if(!routeIds.add(r.id()))throw new IllegalArgumentException("Rota duplicada");
  var ordered=records.stream().filter(c->c.decision().status()!=Association.Status.INCOMPATIVEL&&c.transaction().kind()==Extractor.Kind.PASSAGE&&c.transaction().debitCents()>=0).map(StatementReview.Candidate::transaction).sorted(Comparator.comparing(Extractor.Transaction::time).thenComparing(Extractor.Transaction::id)).collect(java.util.stream.Collectors.toList());
  // Equal timestamps and identical fingerprints are unresolved; do not invent order or remove duplicates.
  var fingerprints=new HashSet<String>();var times=new HashSet<LocalDateTime>();for(var t:ordered)if(!fingerprints.add(AssociationLedger.fingerprint(t))||!times.add(t.time()))return new Result(Status.AMBIGUOUS,List.of());
  var all=new ArrayList<Alignment>();
  for(var route:routes){
   if(route.points().isEmpty())continue;
   int n=ordered.size(),m=route.points().size();
   @SuppressWarnings("unchecked") List<Path>[][] dp=(List<Path>[][])new List[n+1][m+1];
   for(int i=0;i<=n;i++)for(int j=0;j<=m;j++)dp[i][j]=List.of();
   dp[0][0]=List.of(new Path(0,List.of(),List.of(),List.of()));
   for(int i=0;i<=n;i++)for(int j=0;j<=m;j++)for(var path:dp[i][j]){
    if(i<n)dp[i+1][j]=offer(dp[i+1][j],new Path(path.cost()+3,path.pairs(),plus(path.extras(),ordered.get(i).id()),path.missing()));
    if(j<m)dp[i][j+1]=offer(dp[i][j+1],new Path(path.cost()+4,path.pairs(),path.extras(),plus(path.missing(),j)));
    if(i<n&&j<m){var t=ordered.get(i);var p=route.points().get(j);var geo=geography.get(t.id());if(compatible(t,p,geo))dp[i+1][j+1]=offer(dp[i+1][j+1],new Path(path.cost()+matchCost(t,p,geo),plus(path.pairs(),new Pair(t.id(),j,p)),path.extras(),path.missing()));}
   }
   for(var path:dp[n][m])if(!path.pairs().isEmpty())all.add(new Alignment(route.id(),path.cost(),path.pairs(),path.extras(),path.missing()));
  }
  all.sort(Comparator.comparingInt(Alignment::cost).thenComparing(Alignment::routeId));
  if(all.isEmpty())return new Result(Status.NO_MATCH,List.of());
  var best=all.get(0);
  boolean uncertain=!best.extraIds().isEmpty()||!best.missingPoints().isEmpty()||all.size()>1&&all.get(1).cost()<=best.cost()+1;
  return new Result(uncertain?Status.AMBIGUOUS:Status.UNIQUE_CANDIDATE,all.subList(0,Math.min(5,all.size())));
 }
}
