package br.com.pontopedagio.core;
import java.util.*;
/** Bridge only for explicitly resolved identities; incomplete geometry remains pending. */
public final class GeoSequence {
 private GeoSequence(){}
 public static Optional<SequentialAssociation.Route> hypothesis(String id,GeoRouteMatcher.Result spatial,Map<NationalPlazaCatalog.Plaza,Cartografo.Plaza> verified){
  if(spatial.ambiguous()>0||spatial.invalid()>0||spatial.hits().isEmpty())return Optional.empty();
  var points=new ArrayList<SequentialAssociation.Point>();
  for(var hit:spatial.hits()){
   var p=hit.plaza();var v=verified.get(p);
   if(v==null||!GeographicKnowledge.compatible(p.municipality(),v.municipality(),v.state())||!StatementGeography.normalize(StatementGeography.plazaName(p.name())).equals(StatementGeography.normalize(v.name()))||!v.road().equals(p.road())||!v.state().equals(p.uf())||v.kmMeters()!=p.kmMeters()||!StatementGeography.normalize(v.concession()).equals(StatementGeography.normalize(p.concession()))||!v.charges(hit.direction()))return Optional.empty();
   points.add(new SequentialAssociation.Point(v,hit.direction(),null,null));
  }
  return Optional.of(new SequentialAssociation.Route(id,points));
 }
}
