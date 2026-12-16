package br.com.pontopedagio.core;

import java.time.Instant;
import java.util.*;

/**
 * Public concession data that is not guaranteed to be present in the ANTT
 * federal plaza export. These rows are route candidates only: tariff,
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

 public static final String RIOSP_LOCATION_SOURCE=
  "https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ccr-rio-sp/localizacao-das-pracas-de-pedagio";
 public static final String RIOSP_TARIFFS=
  "https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ccr-rio-sp/tarifas-de-pedagio";

 public static final String REGIS_LOCATION_SOURCE=
  "https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/autopista-regis-bittencourt/localizacao-das-pracas-de-pedagio";
 public static final String REGIS_TARIFFS=
  "https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/autopista-regis-bittencourt/tarifas-de-pedagio";

 public static final String VIA_ARAUCARIA_LOCATION_SOURCE=
  "https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/via-araucaria/localizacao-das-pracas-de-pedagio";
 public static final String VIA_ARAUCARIA_TARIFFS=
  "https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/via-araucaria/tarifas-de-pedagio";

 public static final String VIASUL_LOCATION_SOURCE=
  "https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/viasul/localizacao-das-pracas-de-pedagio";
 public static final String VIASUL_TARIFFS=
  "https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/viasul/tarifas-de-pedagio";

 private record Row(String id,String concession,String name,String road,int kmMeters,String uf,
                    String municipality,String lane,String direction,double latitude,
                    double longitude,String sourceUrl){
  NationalPlazaCatalog.Plaza asPlaza(Instant retrievedAt){
   return new NationalPlazaCatalog.Plaza(
    concession,name,NationalPlazaCatalog.normalizeRoad(road),uf,kmMeters,
    municipality,lane,direction,NationalPlazaCatalog.Status.ACTIVE,null,2026,
    Double.toString(latitude),Double.toString(longitude),retrievedAt,sourceUrl);
  }
 }

 private static Row row(String id,String concession,String name,String road,int kmMeters,String uf,
                         String municipality,double latitude,double longitude,String sourceUrl){
  return new Row(id,concession,name,road,kmMeters,uf,municipality,"principal",
   "Crescente/Decrescente",latitude,longitude,sourceUrl);
 }

 private static Row directionalRow(String id,String concession,String name,String road,int kmMeters,String uf,
                                   String municipality,String direction,double latitude,double longitude,
                                   String sourceUrl){
  return new Row(id,concession,name,road,kmMeters,uf,municipality,"principal",direction,
   latitude,longitude,sourceUrl);
 }

 /* Coordinates and km are transcribed from the official ANTT/RioSP location
    documents. Guararema has a distinct coordinate for each travel direction. */
 private static final List<Row> RIOSP=List.of(
  row("riosp.P06","RioSP","Moreira César","BR-116",86900,"SP","Pindamonhangaba",-22.9301278,-45.3606917,RIOSP_LOCATION_SOURCE),
  row("riosp.P04","RioSP","Jacareí","BR-116",165100,"SP","Jacareí",-23.2967167,-46.0079333,RIOSP_LOCATION_SOURCE),
  directionalRow("riosp.P03S","RioSP","Guararema","BR-116",180700,"SP","Guararema","Crescente",-23.3392667,-46.1504889,RIOSP_LOCATION_SOURCE),
  directionalRow("riosp.P03N","RioSP","Guararema","BR-116",182800,"SP","Guararema","Decrescente",-23.3480194,-46.1686889,RIOSP_LOCATION_SOURCE),
  row("riosp.P01","RioSP","Arujá","BR-116",204200,"SP","Arujá",-23.4129361,-46.3605083,RIOSP_LOCATION_SOURCE)
 );

 /* Official ANTT/Régis Bittencourt location page. The Paraná km restarts at
    the state boundary, hence Campina Grande do Sul is km 57,1, not 571,0. */
 private static final List<Row> REGIS=List.of(
  row("regis.P01","Autopista Régis Bittencourt","São Lourenço da Serra","BR-116",298800,"SP","São Lourenço da Serra",-23.787647,-46.913922,REGIS_LOCATION_SOURCE),
  row("regis.P02","Autopista Régis Bittencourt","Miracatu","BR-116",370400,"SP","Miracatu",-24.157869,-47.326280,REGIS_LOCATION_SOURCE),
  row("regis.P03","Autopista Régis Bittencourt","Juquiá","BR-116",426600,"SP","Juquiá",-24.389325,-47.722391,REGIS_LOCATION_SOURCE),
  row("regis.P04","Autopista Régis Bittencourt","Cajati","BR-116",485700,"SP","Cajati",-24.722483,-48.082580,REGIS_LOCATION_SOURCE),
  row("regis.P05","Autopista Régis Bittencourt","Barra do Turvo","BR-116",542900,"SP","Barra do Turvo",-24.964044,-48.412000,REGIS_LOCATION_SOURCE),
  row("regis.P06","Autopista Régis Bittencourt","Campina Grande do Sul","BR-116",57100,"PR","Campina Grande do Sul",-25.289252,-48.933841,REGIS_LOCATION_SOURCE)
 );

 /* Via Araucária is included in full so a route scan can reject or select a
    nearby plaza instead of silently assuming the BR-476 corridor is free. */
 private static final List<Row> VIA_ARAUCARIA=List.of(
  row("via-araucaria.P01","Via Araucária","São Luiz do Purunã","BR-277",140000,"PR","Balsa Nova",-25.4716778,-49.6621833,VIA_ARAUCARIA_LOCATION_SOURCE),
  row("via-araucaria.P02","Via Araucária","Porto Amazonas","BR-277",165700,"PR","Porto Amazonas",-25.4685139,-49.9040583,VIA_ARAUCARIA_LOCATION_SOURCE),
  row("via-araucaria.P03","Via Araucária","Irati","BR-277",256100,"PR","Irati",-25.4361722,-50.7163472,VIA_ARAUCARIA_LOCATION_SOURCE),
  row("via-araucaria.P04","Via Araucária","Imbituva","BR-373",216000,"PR","Imbituva",-25.1572500,-50.5427556,VIA_ARAUCARIA_LOCATION_SOURCE),
  row("via-araucaria.P05","Via Araucária","Lapa","BR-476",191420,"PR","Lapa",-25.7256639,-49.6999917,VIA_ARAUCARIA_LOCATION_SOURCE)
 );

 private static final List<Row> VIASUL=List.of(
  row("viasul.P01","ViaSul","Três Cachoeiras","BR-101",35200,"RS","Três Cachoeiras",-29.520461,-49.996581,VIASUL_LOCATION_SOURCE),
  row("viasul.P02","ViaSul","Santo Antônio da Patrulha","BR-290",19400,"RS","Santo Antônio da Patrulha",-29.885897,-50.448964,VIASUL_LOCATION_SOURCE),
  row("viasul.P03","ViaSul","Gravataí","BR-290",60000,"RS","Gravataí",-29.925023,-50.859104,VIASUL_LOCATION_SOURCE),
  row("viasul.P04","ViaSul","Montenegro","BR-386",426000,"RS","Montenegro",-29.819760,-51.360405,VIASUL_LOCATION_SOURCE),
  row("viasul.P05","ViaSul","Paverama","BR-386",375800,"RS","Paverama",-29.626833,-51.775773,VIASUL_LOCATION_SOURCE),
  row("viasul.P06","ViaSul","Fontoura Xavier","BR-386",262700,"RS","Fontoura Xavier",-28.905316,-52.396797,VIASUL_LOCATION_SOURCE),
  row("viasul.P07","ViaSul","Victor Graeff","BR-386",204400,"RS","Victor Graeff",-28.502039,-52.644709,VIASUL_LOCATION_SOURCE)
 );

 /* The operations page publishes the current eight EPR Sul de Minas
    locations. Coordinates are from the public ARTEMIG location document. */
 private static final List<Row> EPR_SUL_DE_MINAS=List.of(
  row("epr-sul-minas.P01","EPR Sul de Minas","Caldas","BR-459",40550,"MG","Caldas",-21.947222,-46.343889,EPR_LOCATION_SOURCE),
  row("epr-sul-minas.P02","EPR Sul de Minas","Senador José Bento","BR-459",80960,"MG","Senador José Bento",-22.157778,-46.097778,EPR_LOCATION_SOURCE),
  row("epr-sul-minas.P03","EPR Sul de Minas","Santa Rita do Sapucaí","BR-459",116950,"MG","Santa Rita do Sapucaí",-22.253889,-45.824444,EPR_LOCATION_SOURCE),
  row("epr-sul-minas.P04","EPR Sul de Minas","Poços de Caldas","MGC-146",623055,"MG","Poços de Caldas",-21.926667,-46.584444,EPR_LOCATION_SOURCE),
  row("epr-sul-minas.P05","EPR Sul de Minas","Gonçalves","MG-173",51000,"MG","Gonçalves",-22.631111,-45.757222,EPR_LOCATION_SOURCE),
  row("epr-sul-minas.P06","EPR Sul de Minas","Borda da Mata","MG-290",34350,"MG","Borda da Mata",-22.292222,-46.202500,EPR_LOCATION_SOURCE),
  row("epr-sul-minas.P07","EPR Sul de Minas","Ouro Fino","MG-290",71240,"MG","Ouro Fino",-22.283889,-46.532500,EPR_LOCATION_SOURCE),
  row("epr-sul-minas.P08","EPR Sul de Minas","Monte Sião (Free Flow)","MG-459",12750,"MG","Monte Sião",-22.363056,-46.462222,EPR_LOCATION_SOURCE)
 );

 private static final List<Row> ALL=List.of(
  RIOSP,REGIS,VIA_ARAUCARIA,VIASUL,EPR_SUL_DE_MINAS).stream()
   .flatMap(Collection::stream).toList();

 /** Returns a new catalog, preserving federal rows and adding reviewed rows. */
 public static NationalPlazaCatalog.Catalog merge(NationalPlazaCatalog.Catalog national){
  Objects.requireNonNull(national);
  var out=new ArrayList<NationalPlazaCatalog.Plaza>(national.plazas());
  var indexes=new HashMap<String,Integer>();
  for(int i=0;i<out.size();i++)indexes.putIfAbsent(key(out.get(i)),i);
  for(var row:ALL){
   var p=row.asPlaza(national.retrievedAt());
   var k=key(p);var index=indexes.get(k);
   if(index==null){indexes.put(k,out.size());out.add(p);}
   else{
    // The federal export and the concession's location sheet can share the
    // same road/km/municipality while carrying different coordinates. Keep
    // the reviewed concession record so corridor matching uses its official
    // location rather than silently retaining a stale federal point.
    var current=out.get(index);
    if(current.source().equals(NationalPlazaCatalog.URL)||current.source().equals(NationalPlazaCatalog.DATASTORE_URL))out.set(index,p);
   }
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
  return ALL.stream().map(row->row.asPlaza(retrievedAt)).toList();
 }

 public static boolean isRegional(String concession){
  if(concession==null)return false;
  return Set.of("epr_sul_de_minas","riosp","autopista_regis_bittencourt",
   "via_araucaria","viasul").contains(NationalPlazaCatalog.norm(concession));
 }

 public static List<SourceDiscovery.Link> officialLinks(){
  return List.of(
   link("EPR Sul de Minas — localização das praças",EPR_LOCATION_SOURCE,SourceDiscovery.Kind.PLAZAS),
   link("EPR Sul de Minas — tarifas",EPR_TARIFFS,SourceDiscovery.Kind.OPERATOR_LINK),
   link("RioSP — localização das praças",RIOSP_LOCATION_SOURCE,SourceDiscovery.Kind.PLAZAS),
   link("RioSP — tarifas",RIOSP_TARIFFS,SourceDiscovery.Kind.TARIFF),
   link("Régis Bittencourt — localização das praças",REGIS_LOCATION_SOURCE,SourceDiscovery.Kind.PLAZAS),
   link("Régis Bittencourt — tarifas",REGIS_TARIFFS,SourceDiscovery.Kind.TARIFF),
    link("Via Araucária — localização das praças",VIA_ARAUCARIA_LOCATION_SOURCE,SourceDiscovery.Kind.PLAZAS),
    link("Via Araucária — tarifas",VIA_ARAUCARIA_TARIFFS,SourceDiscovery.Kind.TARIFF),
   link("ViaSul — localização das praças",VIASUL_LOCATION_SOURCE,SourceDiscovery.Kind.PLAZAS),
   link("ViaSul — tarifas",VIASUL_TARIFFS,SourceDiscovery.Kind.TARIFF)
  );
 }

 public static List<SourceDiscovery.Link> officialLinks(String concession){
  if(concession==null)return List.of();
  return switch(NationalPlazaCatalog.norm(concession)){
   case "epr_sul_de_minas" -> List.of(
    link("EPR Sul de Minas — localização das praças",EPR_LOCATION_SOURCE,SourceDiscovery.Kind.PLAZAS),
    link("EPR Sul de Minas — tarifas",EPR_TARIFFS,SourceDiscovery.Kind.OPERATOR_LINK));
   case "riosp" -> List.of(
    link("RioSP — localização das praças",RIOSP_LOCATION_SOURCE,SourceDiscovery.Kind.PLAZAS),
    link("RioSP — tarifas",RIOSP_TARIFFS,SourceDiscovery.Kind.TARIFF));
   case "autopista_regis_bittencourt" -> List.of(
    link("Régis Bittencourt — localização das praças",REGIS_LOCATION_SOURCE,SourceDiscovery.Kind.PLAZAS),
    link("Régis Bittencourt — tarifas",REGIS_TARIFFS,SourceDiscovery.Kind.TARIFF));
   case "via_araucaria" -> List.of(
    link("Via Araucária — localização das praças",VIA_ARAUCARIA_LOCATION_SOURCE,SourceDiscovery.Kind.PLAZAS),
    link("Via Araucária — tarifas",VIA_ARAUCARIA_TARIFFS,SourceDiscovery.Kind.TARIFF));
   case "viasul" -> List.of(
    link("ViaSul — localização das praças",VIASUL_LOCATION_SOURCE,SourceDiscovery.Kind.PLAZAS),
    link("ViaSul — tarifas",VIASUL_TARIFFS,SourceDiscovery.Kind.TARIFF));
   default -> List.of();
  };
 }

 private static SourceDiscovery.Link link(String label,String url,SourceDiscovery.Kind kind){
  var uri=java.net.URI.create(url);
  return new SourceDiscovery.Link(label,uri,kind,uri,SourceDiscovery.ContractStatus.UNCONFIRMED);
 }

 private static String key(NationalPlazaCatalog.Plaza p){
  return String.join("|",NationalPlazaCatalog.norm(p.road()),p.uf(),Integer.toString(p.kmMeters()),
   NationalPlazaCatalog.norm(p.municipality()));
 }
}
