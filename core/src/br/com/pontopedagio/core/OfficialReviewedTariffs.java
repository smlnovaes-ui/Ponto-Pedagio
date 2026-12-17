package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Reviewed passenger-car tables for Via Cristais and Ecovias Rio Minas. */
public final class OfficialReviewedTariffs {
 private OfficialReviewedTariffs(){}
 public static final String CRISTAIS="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/via-cristais/revisoes-e-reajustes/tarifas-de-pedagio";
 public static final String CRISTAIS_LOCATION="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/via-cristais/revisoes-e-reajustes/localizacao-das-pracas-de-pedagio";
 public static final String RIO_MINAS="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ecoriominas/revisoes-e-reajustes/tarifas-de-pedagios";
 public static final String ECOPONTE="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ecoponte/tarifas-de-pedagio";
 public static final String ECOPONTE_LOCATION="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/ecoponte/localizacao-das-pracas-de-pedagio";
 public static final String ECOPONTE_RULE="https://www.gov.br/antt/pt-br/assuntos/ultimas-noticias-antt/antt-aprova-revisao-e-reajuste-da-tarifa-de-pedagio-da-ponte-rio-niteroi";
 public static final String FLUMINENSE="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/autopista-fluminense/tarifas-de-pedagio";
 public static final String FLUMINENSE_LOCATION="https://www.gov.br/antt/pt-br/assuntos/rodovias/concessionarias/lista-de-concessoes/autopista-fluminense/localizacao-das-pracas-de-pedagio";
 public static final String FLUMINENSE_RULE="https://www.gov.br/antt/pt-br/assuntos/ultimas-noticias-antt/antt-aprova-revisao-e-reajuste-das-tarifas-de-pedagio-da-br-101-rj";
 public static final String RIO_MINAS_RULE="https://www.ecoviasriominas.com.br/noticias/releases/reajuste-de-tarifas-de-pedagio-da-ecovias-rio-minas-passa-a-valer-neste-domingo-22-03-254239";
 public static final Instant OBSERVED=Instant.parse("2026-12-17T19:23:00Z");
 private static final Instant NEW_OBSERVED=Instant.parse("2026-12-17T20:12:00Z");
 public record Site(String concession,String name,String road,String uf,String city,int km,int number,
                    String price,String lat,String lon,String source,LocalDate from){}
 private static final LocalDate TODAY=LocalDate.of(2026,12,17),RIO_START=LocalDate.of(2026,3,22);
 private static final List<Site> SITES=List.of(
  new Site("Ecovias Ponte","Niteroí-1","BR-101","RJ","Niterói",322230,1,"6.90","-22.877944","-43.115734",ECOPONTE,LocalDate.of(2026,12,1)),
  new Site("Autopista Fluminense","Casimiro de Abreu","BR-101","RJ","Casimiro de Abreu",192820,1,"10.80","-22.476441","-42.088519",FLUMINENSE,LocalDate.of(2026,9,9)),
  new Site("Autopista Fluminense","Conselheiro Josino","BR-101","RJ","Campos dos Goytacazes",40500,2,"10.80","-21.552594","-41.331597",FLUMINENSE,LocalDate.of(2026,9,9)),
  new Site("Autopista Fluminense","Rio Bonito","BR-101","RJ","Rio Bonito",252850,3,"10.80","-22.687469","-42.539855",FLUMINENSE,LocalDate.of(2026,9,9)),
  new Site("Autopista Fluminense","São Gonçalo","BR-101","RJ","São Gonçalo",299690,4,"10.80","-22.774713","-42.9455",FLUMINENSE,LocalDate.of(2026,9,9)),
  new Site("Autopista Fluminense","Serrinha","BR-101","RJ","Campos dos Goytacazes",123070,5,"10.80","-22.04975","-41.685157",FLUMINENSE,LocalDate.of(2026,9,9)),
  new Site("Via Cristais","P1 - Paracatu","BR-040","MG","Paracatu",17650,1,"12.10","-17.0983","-47.0262",CRISTAIS,TODAY),
  new Site("Via Cristais","P2 - Lagoa Grande","BR-040","MG","Lagoa Grande",91295,2,"12.20","-17.506","-46.5647",CRISTAIS,TODAY),
  new Site("Via Cristais","P3 - João Pinheiro","BR-040","MG","João Pinheiro",172985,3,"12.40","-17.9458","-46.0343",CRISTAIS,TODAY),
  new Site("Via Cristais","P4 - São Gonçalo do Abaeté","BR-040","MG","São Gonçalo do Abaeté",254100,4,"12.20","-18.1327","-45.4082",CRISTAIS,TODAY),
  new Site("Via Cristais","P5 - Felixlândia","BR-040","MG","Felixlândia",328705,5,"12.30","-18.5654","-45.0212",CRISTAIS,TODAY),
  new Site("Via Cristais","P6 - Curvelo","BR-040","MG","Curvelo",405353,6,"12.50","-19.0793","-44.655",CRISTAIS,TODAY),
  new Site("Via Cristais","P7 - Capim Branco","BR-040","MG","Capim Branco",487341,7,"16.60","-19.6012","-44.222",CRISTAIS,TODAY),
  new Site("Ecovias Rio Minas","P04 Viúva Graça","BR-116","RJ","Seropédica",211674,4,"17.20","-22.716277","-43.716858",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P05 Viúva Graça (B)","BR-116","RJ","Seropédica",213103,5,"17.20","-22.715213","-43.730252",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P06 Itaguaí","BR-493","RJ","Itaguaí",112700,6,"11.00","-22.820833","-43.805",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P07 Magé","BR-116","RJ","Magé",118200,7,"20.20","-22.607222","-43.028611",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P08 Guapimirim","BR-493","RJ","Guapimirim",13860,8,"21.00","-22.67","-42.98",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P09 Leopoldina","BR-116","MG","Leopoldina",784320,9,"14.50","-21.638611","-42.710277",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P10 Laranjal","BR-116","MG","Laranjal",724020,10,"12.80","-21.278333","-42.412222",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P11 São Francisco do Glória","BR-116","MG","São Francisco do Glória",664000,11,"11.80","-20.823611","-42.321111",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P12 São João do Manhuaçu","BR-116","MG","São João do Manhuaçu",610940,12,"9.70","-20.430277","-42.163055",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P13 Santa Bárbara do Leste","BR-116","MG","Santa Bárbara do Leste",551880,13,"10.70","-19.991666","-42.143611",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P14 Inhapim","BR-116","MG","Inhapim",488700,14,"13.20","-19.468055","-42.133888",RIO_MINAS,RIO_START),
  new Site("Ecovias Rio Minas","P15 Engenheiro Caldas","BR-116","MG","Engenheiro Caldas",433600,15,"10.60","-19.027777","-41.989444",RIO_MINAS,RIO_START)
 );
 public static Optional<Site> find(NationalTollCatalog.Toll t){
  if(!TollSemantics.active(t)||TollSemantics.kind(t)!=TollSemantics.Kind.PHYSICAL)return Optional.empty();
  return SITES.stream().filter(s->s.road().equals(t.road())&&s.uf().equals(t.uf())&&s.km()==t.kmMeters()&&
   NationalPlazaCatalog.norm(s.concession()).equals(NationalPlazaCatalog.norm(t.concession()))&&
   NationalPlazaCatalog.norm(s.name()).equals(NationalPlazaCatalog.norm(t.name()))&&
   NationalPlazaCatalog.norm(s.city()).equals(NationalPlazaCatalog.norm(t.municipality()))).findFirst();
 }
 public static NationalTollCatalog.Catalog apply(NationalTollCatalog.Catalog catalog){
  return applyAt(catalog,null,OBSERVED);
 }
 private static NationalTollCatalog.Catalog applyAt(NationalTollCatalog.Catalog catalog,String source,Instant observed){
  var rows=new ArrayList<NationalTollCatalog.Toll>();
  for(var t:catalog.tolls()){
   var match=find(t);
   if(match.isPresent()){
    var s=match.get();
    if(source!=null&&!source.equals(s.source())){rows.add(t);continue;}
    Instant evidence=source==null&&(s.source().equals(FLUMINENSE)||s.source().equals(ECOPONTE))?NEW_OBSERVED:observed;
    // Preserve newer verified evidence and any later effective tariff.
    if((t.sourceKind()!=NationalTollCatalog.SourceKind.AUXILIARY&&t.carTariff()!=null&&t.retrievedAt().isAfter(evidence))||
       (t.validFrom()!=null&&t.validFrom().isAfter(evidence.atZone(ZoneId.of("America/Sao_Paulo")).toLocalDate()))){rows.add(t);continue;}
    t=new NationalTollCatalog.Toll(t.id(),t.name(),t.concession(),t.road(),t.uf(),t.municipality(),t.kmMeters(),
     s.lat(),s.lon(),t.regulator(),s.source().equals(ECOPONTE)?"Decrescente":s.source().equals(FLUMINENSE)&&s.number()==4?"Crescente":"Crescente e Decrescente",t.type(),t.status(),Map.of("categoria_1",new BigDecimal(s.price())),
     s.from(),null,NationalTollCatalog.SourceKind.OFFICIAL_ANTT,s.source(),evidence);
   }
   rows.add(t);
  }
  return new NationalTollCatalog.Catalog(rows,catalog.retrievedAt(),catalog.rejected(),catalog.coveredUfs());
 }
 /** Reobserve only a complete, unchanged reviewed table. Changed prices require review. */
 public static NationalTollCatalog.Catalog reobserve(NationalTollCatalog.Catalog catalog,String source,String html,Instant observed){
  if(!Set.of(CRISTAIS,RIO_MINAS,FLUMINENSE,ECOPONTE).contains(source))throw new IllegalArgumentException("Fonte desconhecida");
  String text=html.toLowerCase(Locale.ROOT);
  if(!text.contains(source.equals(CRISTAIS)?"via cristais":source.equals(FLUMINENSE)?"autopista fluminense":source.equals(ECOPONTE)?"ecovias ponte":"ecovias rio minas"))
   throw new IllegalArgumentException("Concessionária não identificada");
  var parsed=AnttTableReader.parseRaw(html,observed);
  var prices=new HashMap<Integer,Set<Long>>();
  for(var c:parsed.candidates())prices.computeIfAbsent(c.plazaNumber(),k->new HashSet<>()).add(c.cents());
  for(var s:SITES)if(s.source().equals(source)){
   var expected=new BigDecimal(s.price()).movePointRight(2).longValueExact();
   if(!Set.of(expected).equals(prices.get(s.number())))throw new IllegalArgumentException("Tabela alterada ou incompleta");
  }
  return applyAt(catalog,source,observed);
 }
}
