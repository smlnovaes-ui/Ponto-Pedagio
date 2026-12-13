package br.com.pontopedagio.core;
import java.util.*;
/** Regional directed graph pilot, prepared offline. Never implies network or toll coverage. */
public final class LocalRoadGraph{
 private LocalRoadGraph(){}
 public record Node(int id,GeoRouteMatcher.Coordinate point){public Node{Objects.requireNonNull(point);}}
 public record Edge(int from,int to,int meters,int seconds,String road){public Edge{if(from==to||meters<=0||seconds<=0||road==null)throw new IllegalArgumentException("Aresta inválida");}}
 public enum Status{CANDIDATE,OUTSIDE,NO_ROUTE,LIMIT}
 public record Result(Status status,List<Edge> edges,long meters,long seconds){public Result{edges=List.copyOf(edges);}}
 public static final class Graph{
  private final Map<Integer,Node> nodes;
  private final Map<Integer,List<Edge>> adjacency;
  private final String source;
  public Graph(List<Node> sourceNodes,List<Edge> edges,String source){
   if(source==null||source.isBlank()||sourceNodes.size()>200000||edges.size()>500000)throw new IllegalArgumentException("Grafo inválido");
   this.source=source;var n=new HashMap<Integer,Node>();var a=new HashMap<Integer,List<Edge>>();
   for(var node:sourceNodes)if(n.put(node.id(),node)!=null)throw new IllegalArgumentException("Nó duplicado");
   for(var e:edges){if(!n.containsKey(e.from())||!n.containsKey(e.to()))throw new IllegalArgumentException("Nó ausente");a.computeIfAbsent(e.from(),k->new ArrayList<>()).add(e);}
   nodes=Map.copyOf(n);var copy=new HashMap<Integer,List<Edge>>();a.forEach((k,v)->copy.put(k,List.copyOf(v)));adjacency=Map.copyOf(copy);
  }
  public String source(){return source;}
  public Result route(int origin,int destination,int visitBudget){
   if(visitBudget<1||visitBudget>200000)throw new IllegalArgumentException("Limite inválido");
   if(!nodes.containsKey(origin)||!nodes.containsKey(destination))return new Result(Status.OUTSIDE,List.of(),0,0);
   if(origin==destination)return new Result(Status.NO_ROUTE,List.of(),0,0);
   record Step(int node,long cost){}
   var queue=new PriorityQueue<Step>(Comparator.comparingLong(Step::cost).thenComparingInt(Step::node));var cost=new HashMap<Integer,Long>();var previous=new HashMap<Integer,Edge>();
   cost.put(origin,0L);queue.add(new Step(origin,0));int visits=0;
   while(!queue.isEmpty()){
    var s=queue.remove();if(s.cost()!=cost.get(s.node()))continue;
    if(++visits>visitBudget)return new Result(Status.LIMIT,List.of(),0,0);
    if(s.node()==destination){var path=new ArrayList<Edge>();int cur=destination;long meters=0;while(cur!=origin){var e=previous.get(cur);path.add(e);meters+=e.meters();cur=e.from();}Collections.reverse(path);return new Result(Status.CANDIDATE,path,meters,s.cost());}
    for(var e:adjacency.getOrDefault(s.node(),List.of())){long next=s.cost()+e.seconds();if(next<cost.getOrDefault(e.to(),Long.MAX_VALUE)){cost.put(e.to(),next);previous.put(e.to(),e);queue.add(new Step(e.to(),next));}}
   }
   return new Result(Status.NO_ROUTE,List.of(),0,0);
  }
 }
}
