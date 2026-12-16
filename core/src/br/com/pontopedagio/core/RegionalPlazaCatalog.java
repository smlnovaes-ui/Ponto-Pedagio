package br.com.pontopedagio.core;

import java.time.Instant;
import java.util.*;

/**
 * Public concession data that is not guaranteed to be present in the ANTT
 * federal plaza export.  These rows are route candidates only: tariff,
 * direction and historical operation still require independent validation.
 */
public final class RegionalPlazaCatalog {
 private RegionalPlazaCatalog(){}

 public static final String EPR_OPERATIONS=
  "https://eprsuldeminas.com.br/operacoes/";
 public static final String EPR_LOCATION_SOURCE=
  "https://artemig.mg.gov.br/wp-content/uploads/2025/10/PER_Lote-2.pdf";
 public static final String EPR_TARIFFS=
  "https://eprsuldeminas.com.br/tarifa-de-pedagio/";

 private record Row(String id,String name,String road,int kmMeters,String municipality,
                    double latitude,double longitude){
  NationalPlazaCatalog.Plaza asPlaza(Instant retrievedAt){
   return new NationalPlazaCatalog.Plaza(
    "EPR Sul de Minas",name,NationalPlazaCatalog.normalizeRoad(road),"MG",kmMeters,
    municipality,"dupla","ambos",NationalPlazaCatalog.Status.ACTIVE,null,2026,
    Double.toString(latitude),Double.toString(longitude),retrievedAt,EPR_LOCATION_SOURCE);
  }
 }

 /* The operations page publishes the current eight locations.  Coordinates
    are from the public ARTEMIG location document linked to the concession. */
 private static final List<Row> EPR_SUL_DE_MINAS=List.of(
  new Row("epr-sul-minas.P01","Caldas","BR-459",40550,"Caldas",-21.947222,-46.343889),
  new Row("epr-sul-minas.P02","Senador José Bento","BR-459",80960,"Senador José Bento",-22.157778,-46.097778),
  new Row("epr-sul-minas.P03","Santa Rita do Sapucaí","BR-459",116950,"Santa Rita do Sapucaí",-22.253889,-45.824444),
  new Row("epr-sul-minas.P04","Poços de Caldas","MGC-146",623055,"Poços de Caldas",-21.926667,-46.584444),
  new Row("epr-sul-minas.P05","Gonçalves","MG-173",51000,"Gonçalves",-22.631111,-45.757222),
  new Row("epr-sul-minas.P06","Borda da Mata","MG-290",34350,"Borda da Mata",-22.292222,-46.202500),
  new Row("epr-sul-minas.P07","Ouro Fino","MG-290",71240,"Ouro Fino",-22.283889,-46.532500),
  new Row("epr-sul-minas.P08","Monte Sião (Free Flow)","MG-459",12750,"Monte Sião",-22.363056,-46.462222)
 );

 /** Returns a new catalog, preserving the federal rows and adding regional rows. */
 public static NationalPlazaCatalog.Catalog merge(NationalPlazaCatalog.Catalog national){
  Objects.requireNonNull(national);
  var out=new ArrayList<NationalPlazaCatalog.Plaza>(national.plazas());
  var keys=new HashSet<String>();
  for(var p:out)keys.add(key(p));
  for(var row:EPR_SUL_DE_MINAS){
   var p=row.asPlaza(national.retrievedAt());
   if(keys.add(key(p)))out.add(p);
  }
  return new NationalPlazaCatalog.Catalog(out,national.rejected(),national.retrievedAt());
 }

 /** Regional-only fallback used when the federal download is unavailable. */
 public static NationalPlazaCatalog.Catalog fallback(Instant retrievedAt){
  Objects.requireNonNull(retrievedAt);
  return new NationalPlazaCatalog.Catalog(reviewed(retrievedAt),0,retrievedAt);
 }

 public static List<NationalPlazaCatalog.Plaza> reviewed(Instant retrievedAt){
  Objects.requireNonNull(retrievedAt);
  return EPR_SUL_DE_MINAS.stream().map(row->row.asPlaza(retrievedAt)).toList();
 }

 public static boolean isRegional(String concession){
  return concession!=null&&NationalPlazaCatalog.norm(concession).equals("epr_sul_de_minas");
 }

 public static List<SourceDiscovery.Link> officialLinks(){
  var operations=java.net.URI.create(EPR_OPERATIONS);
  return List.of(
   new SourceDiscovery.Link("EPR Sul de Minas — localização das praças",operations,
    SourceDiscovery.Kind.PLAZAS,operations,SourceDiscovery.ContractStatus.UNCONFIRMED),
   new SourceDiscovery.Link("EPR Sul de Minas — tarifas",java.net.URI.create(EPR_TARIFFS),
    SourceDiscovery.Kind.OPERATOR_LINK,operations,SourceDiscovery.ContractStatus.UNCONFIRMED)
  );
 }

 private static String key(NationalPlazaCatalog.Plaza p){
  return String.join("|",NationalPlazaCatalog.norm(p.road()),p.uf(),Integer.toString(p.kmMeters()),
   NationalPlazaCatalog.norm(p.municipality()));
 }
}
