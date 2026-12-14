package br.com.pontopedagio.core;
import java.util.*;
/** Candidate precision rules inspired by GeocodeBR, independent of its Python runtime.
 *  Input must already have verified provenance, structured address and transformed WGS84 coordinates.
 *  Never converts a city/CEP centroid into a resolved street or treats an approximation as exact.
 */
public final class GeocodeEvidence {
 private GeocodeEvidence(){}
 public enum Decision { EXACT_CANDIDATE, REFERENCE_REQUIRES_CONFIRMATION, PENDING }
 public record Candidate(AddressResolver.Entry entry,String precision,String matchType,Double deviationMeters,boolean tied){}
 public static Decision assess(Candidate c){
  if(c==null||c.entry()==null||c.tied()||c.deviationMeters()==null||!Double.isFinite(c.deviationMeters())||c.deviationMeters()<0||c.precision()==null||c.matchType()==null)return Decision.PENDING;
  var p=c.entry().point();
  if(p.lat()<-34||p.lat()>6||p.lon()<-74||p.lon()>-28)return Decision.PENDING;
  if(c.precision().equals("numero")&&c.matchType().matches("dn0[1-4]")&&c.deviationMeters()<=50)return Decision.EXACT_CANDIDATE;
  String code=switch(c.precision()){case "numero"->"n";case "numero_aproximado"->"a";case "logradouro"->"[lr]";default->"!";};
  if(!code.equals("!")&&c.matchType().matches("[dp]"+code+"0[1-4]")&&c.deviationMeters()<=250)return Decision.REFERENCE_REQUIRES_CONFIRMATION;
  return Decision.PENDING;
 }
}
