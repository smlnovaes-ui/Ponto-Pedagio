package br.com.pontopedagio.core;
import java.net.URI;
import java.time.LocalDate;
import java.util.*;
/** Public research starting points, not a catalog of all concessions or a proof of jurisdiction. */
public final class ResearchSources {
 private ResearchSources(){}
 public record Lead(String label,URI url,boolean historical){}
 public static List<Lead> leads(String uf){
  var out=new ArrayList<Lead>();
  out.add(new Lead("ANTT — concessões federais",URI.create(SourceDiscovery.DIRECTORY),true));
  out.add(new Lead("ANTT — legislação",URI.create("https://anttlegis.antt.gov.br/"),true));
  switch(uf.strip().toUpperCase(Locale.ROOT)){
   case "SP" -> {
    out.add(new Lead("ARTESP — tarifas e histórico de contratos",URI.create("https://www.artesp.sp.gov.br/artesp/setor-regulado/rodovia/pedagios"),true));
    out.add(new Lead("ANTT/RioSP — localização das praças",URI.create(RegionalPlazaCatalog.RIOSP_LOCATION_SOURCE),false));
    out.add(new Lead("ANTT/Régis Bittencourt — localização das praças",URI.create(RegionalPlazaCatalog.REGIS_LOCATION_SOURCE),false));
   }
   case "RJ" -> out.add(new Lead("AGETRANSP — concessionárias e tarifas",URI.create("https://www.agetransp.rj.gov.br/transparencia/perguntas-frequentes"),true));
   case "MG" -> {
    out.add(new Lead("ARTEMIG — regulação de transportes",URI.create("https://artemig.mg.gov.br/"),true));
    out.add(new Lead("EPR Sul de Minas — localização das praças",URI.create(RegionalPlazaCatalog.EPR_OPERATIONS),false));
    out.add(new Lead("EPR Sul de Minas — tarifas",URI.create(RegionalPlazaCatalog.EPR_TARIFFS),true));
   }
   case "PR" -> {
    out.add(new Lead("ANTT/Via Araucária — localização das praças",URI.create(RegionalPlazaCatalog.VIA_ARAUCARIA_LOCATION_SOURCE),false));
    out.add(new Lead("ANTT/Via Araucária — tarifas",URI.create(RegionalPlazaCatalog.VIA_ARAUCARIA_TARIFFS),true));
   }
   case "RS" -> {
    out.add(new Lead("AGERGS — agência reguladora",URI.create("https://agergs.rs.gov.br/"),true));
    out.add(new Lead("ANTT/ViaSul — localização das praças",URI.create(RegionalPlazaCatalog.VIASUL_LOCATION_SOURCE),false));
    out.add(new Lead("ANTT/ViaSul — tarifas",URI.create(RegionalPlazaCatalog.VIASUL_TARIFFS),true));
   }
  }
  return List.copyOf(out);
 }
 public static List<String> researchTerms(String road,String uf,String concession,LocalDate day){
  Objects.requireNonNull(day);
  String scope=String.join(" ",road.strip(),uf.strip(),concession.strip()).strip();
  if(scope.isBlank())throw new IllegalArgumentException("Identificação insuficiente");
  return List.of(scope+" tarifa integral pedágio "+day.getYear()+" resolução vigência",scope+" concessionária praça pedágio "+day.getYear()+" reajuste",scope+" operação praça km sentido "+day.getYear());
 }
}
