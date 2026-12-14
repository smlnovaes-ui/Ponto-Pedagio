package br.com.pontopedagio.core;
import static br.com.pontopedagio.core.GeocodeEvidence.*;
public class GeocodeEvidenceTest {
 static int n;static void ok(boolean b){if(!b)throw new AssertionError(n);n++;}
 public static void main(String[] args){
  var e=new AddressResolver.Entry("Rua A 12","Cidade A","SP",new GeoRouteMatcher.Coordinate(-22,-45),"fixture");
  ok(assess(new Candidate(e,"numero","dn01",30.0,false))==Decision.EXACT_CANDIDATE);
  ok(assess(new Candidate(e,"numero","pn01",30.0,false))==Decision.REFERENCE_REQUIRES_CONFIRMATION);
  ok(assess(new Candidate(e,"numero_aproximado","da03",50.0,false))==Decision.REFERENCE_REQUIRES_CONFIRMATION);
  ok(assess(new Candidate(e,"logradouro","dl04",100.0,false))==Decision.REFERENCE_REQUIRES_CONFIRMATION);
  for(String coarse:new String[]{"municipio","localidade","cep"})ok(assess(new Candidate(e,coarse,"dm01",0.0,false))==Decision.PENDING);
  ok(assess(new Candidate(e,"numero","dn01",0.0,true))==Decision.PENDING);
  ok(assess(new Candidate(e,"numero","dn01",null,false))==Decision.PENDING);
  ok(assess(new Candidate(e,"numero","dn01",Double.NaN,false))==Decision.PENDING);
  ok(assess(new Candidate(e,"numero","dn01",400.0,false))==Decision.PENDING);
  System.out.println(n+" verificações de precisão geográfica (fixture) aprovadas");
 }
}
