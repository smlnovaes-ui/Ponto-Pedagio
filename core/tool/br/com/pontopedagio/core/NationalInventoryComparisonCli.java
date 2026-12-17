package br.com.pontopedagio.core;

import java.nio.file.*;
import java.time.Instant;
import java.util.*;

/** Compare the local inventory with the dated ANTT CSV without importing ambiguous rows. */
public final class NationalInventoryComparisonCli {
 private static String key(NationalTollCatalog.Toll t){
  String name=NationalPlazaCatalog.norm(t.name());
  if(t.uf().equals("SP")&&t.road().equals("BR-116")&&
    (t.kmMeters()==87000||t.kmMeters()==86900)&&
    Set.of("moreira_cesar","moreira_cesar_norte","moreira_cesar_sul").contains(name)&&
    NationalPlazaCatalog.norm(t.municipality()).equals("pindamonhangaba"))
   return "SP|BR-116|86900|moreira_cesar";
  if(t.uf().equals("MG")&&t.road().equals("BR-381")&&
    NationalPlazaCatalog.norm(t.concession()).equals("nova_381")&&name.equals("free_flow_joao_monlevade_p02")&&
    (t.kmMeters()==342270||t.kmMeters()==345270))
   return "MG|BR-381|345270|free_flow_joao_monlevade_p02";
  return NationalTollCatalog.identity(t);
 }
 public static void main(String[] args)throws Exception{
  if(args.length!=3)throw new IllegalArgumentException("catalogo antt_csv saida_tsv");
  var local=NationalTollCatalog.decode(Files.readString(Path.of(args[0])));
  var antt=NationalPlazaCatalog.parseOfficialSnapshot(Files.readString(Path.of(args[1])),Instant.parse("2026-12-17T19:02:00Z"));
  var keys=new HashSet<String>();local.tolls().forEach(t->keys.add(key(t)));
  var official=NationalTollCatalog.fromAntt(antt,NationalPlazaCatalog.URL);
  var missing=official.tolls().stream().filter(t->!keys.contains(key(t))).toList();
  var out=new StringBuilder("uf\trodovia\tkm_m\tpraca\tconcessao\tsituacao\n");
  for(var t:missing)out.append(String.join("\t",List.of(t.uf(),t.road(),Integer.toString(t.kmMeters()),t.name(),t.concession(),t.status()))).append('\n');
  Files.writeString(Path.of(args[2]),out);
  System.out.println("ANTT aceitas="+official.tolls().size()+" rejeitadas="+antt.rejected()+
   " sem correspondência="+missing.size()+" UFs="+official.coveredUfs().size());
 }
}
