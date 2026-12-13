package br.com.pontopedagio.core;
import java.util.*;
/** Reviewed public geographic relations; compatibility is not proof of passage or exact district. */
public final class GeographicKnowledge {
 private GeographicKnowledge(){}
 public record Relation(String locality,String municipality,String uf,String source){}
 public static List<Relation> reviewed(){return List.of(
  new Relation("Moreira César","Pindamonhangaba","SP","https://geoftp.ibge.gov.br/cartas_e_mapas/mapas_para_fins_de_levantamentos_estatisticos/censo_demografico_2022/mapas_e_descritivos_de_setores_censitarios/SP/3538006/35380061000/MSU/353800610000126/A3_353800610000126_MSU.pdf"),
  new Relation("Pinda","Pindamonhangaba","SP","https://www.pindamonhangaba.sp.gov.br/noticias/cultura-e-turismo/pinda-inaugura-revitalizacao-da-entrada-da-cidade-e-mosaico-em-homenagem-a-padroeira")
 );}
 public static boolean compatible(String reported,String municipality,String uf){
  return compatible(reported,municipality,uf,reviewed());
 }
 public static boolean compatible(String reported,String municipality,String uf,List<Relation> relations){
  String a=StatementGeography.normalize(reported),b=StatementGeography.normalize(municipality);
  if(a.isBlank())return true;
  if(a.equals(b))return true;
  var parents=new HashSet<String>();
  for(var r:relations)if(r.uf().equalsIgnoreCase(uf)&&StatementGeography.normalize(r.locality()).equals(a))parents.add(StatementGeography.normalize(r.municipality()));
  return parents.size()==1&&parents.contains(b);
 }
}
