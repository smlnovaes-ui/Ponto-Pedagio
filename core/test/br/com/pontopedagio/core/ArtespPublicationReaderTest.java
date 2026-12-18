package br.com.pontopedagio.core;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public final class ArtespPublicationReaderTest {
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 static final String ID="ae9b25c2-b16b-4c00-7d6a-08ded10f1aa0";
 static final String CORR="07e6452c-0c9d-470d-1ec9-08ded10f9484";
 static URI uri(String id){return URI.create("https://do-api-web-search.doe.sp.gov.br/v2/publications/"+id);}
 static NationalTollCatalog.Toll toll(String type){
  return new NationalTollCatalog.Toll("p","Jaguariúna","Renovias Concessionária S.A.","SP-340","SP","Jaguariúna",123500,
   "-22","-47","ARTESP","Ambos",type,"Ativa",Map.of("categoria_1",new BigDecimal("8.00")),
   LocalDate.parse("2026-01-01"),null,NationalTollCatalog.SourceKind.OFFICIAL_STATE,"https://www.artesp.sp.gov.br",Instant.now());
 }
 static byte[] publication(String id,String title,String text,String road,String km,String price){
  String html=text+"<table><tr><td>Renovias</td><td>LOTE 11 PRAÇAS DE PEDÁGIO</td><td>LOCALIZAÇÃO (KM)</td><td>PASSEIO</td><td>COMERCIAL</td></tr>"+
   "<tr><td>Rodovia</td><td>"+road+"</td><td>JAGUARIÚNA</td><td>"+km+"</td><td>R$ "+price+"</td></tr></table>";
  String json="{\"id\":\""+id+"\",\"title\":\""+title+"\",\"firstLevelSectionName\":\"Atos Normativos\",\"content\":\""+html+"\"}";
  return json.getBytes(StandardCharsets.UTF_8);
 }
 static final String ORIGINAL="HOMOLOGA e PUBLICA as tarifas de pedágio conforme o Anexo 1 que deverão vigorar a partir das 00:00:00 hora de 1º de julho de 2026 para as Concessionárias: Renovias, conforme os respectivos contratos";
 static final String FIX="RETIFICA as tarifas de pedágio aprovadas pela Deliberação ARTESP nº 467, referentes à Concessionária Renovias, para que passem a constar os valores. As tarifas retificadas deverão vigorar a partir das 00h00 do dia 1º de julho de 2026.";
 static final Instant NOW=Instant.parse("2026-12-18T12:00:00Z");
 public static void main(String[] args){
  var t=toll("Praça física");var cat=new NationalTollCatalog.Catalog(List.of(t),Instant.EPOCH,0,Set.of("SP"));
  var a=ArtespPublicationReader.parse(uri(ID),publication(ID,"DELIBERAÇÃO ARTESP Nº 467",ORIGINAL,"SP-340","123+500","8,50"),NOW,cat).orElseThrow();
  var b=ArtespPublicationReader.parse(uri(CORR),publication(CORR,"DELIBERAÇÃO ARTESP Nº 480",FIX,"SP-340","123+500","8,80"),NOW,cat).orElseThrow();
  var batch=ArtespPublicationReader.consolidate(List.of(b,a),cat);
  check(!batch.pending()&&batch.revisions().size()==1&&batch.revisions().get(0).price().equals(new BigDecimal("8.80")),"retificação prevalece");
  check(batch.supersedes().get(uri(CORR)).equals(uri(ID)),"vínculo do ato");
  check(ArtespPublicationReader.consolidate(List.of(b),cat).pending(),"ato de referência ausente");
  check(ArtespPublicationReader.parse(URI.create("https://example.com/v2/publications/"+ID),publication(ID,"DELIBERAÇÃO ARTESP Nº 467",ORIGINAL,"SP-340","123+500","8,50"),NOW,cat).isEmpty(),"origem externa");
  check(ArtespPublicationReader.parse(uri(ID),publication(ID,"DELIBERAÇÃO ARTESP Nº 467",ORIGINAL,"SP-340","123+501","8,50"),NOW,cat).isEmpty(),"km divergente");
  var ff=new NationalTollCatalog.Catalog(List.of(toll("Free Flow")),Instant.EPOCH,0,Set.of("SP"));
  check(ArtespPublicationReader.parse(uri(ID),publication(ID,"DELIBERAÇÃO ARTESP Nº 467",ORIGINAL,"SP-340","123+500","8,50"),NOW,ff).isEmpty(),"free flow não é praça física");
  var missing=ArtespPublicationReader.parse(uri(CORR),publication(CORR,"DELIBERAÇÃO ARTESP Nº 480",FIX,"SP-340","123+500","8,80"),NOW,cat).orElseThrow();
  var onlyCorrection=ArtespPublicationReader.consolidate(List.of(new ArtespPublicationReader.Result(a.source(),a.number(),null,a.effective(),a.hash(),a.observed(),List.of()),missing),cat);
  check(!onlyCorrection.pending()&&onlyCorrection.revisions().size()==1,"linha publicada só na retificação");
  var thirdUri=uri("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
  var old=b.revisions().get(0);
  var thirdRevision=new TariffRevisionLedger.Revision(old.identity(),old.from(),old.through(),new BigDecimal("9.10"),
   thirdUri,old.sha256(),NOW);
  var third=new ArtespPublicationReader.Result(thirdUri,490,480,a.effective(),old.sha256(),NOW,List.of(thirdRevision));
  var chain=ArtespPublicationReader.consolidate(List.of(third,b,a),cat);
  check(!chain.pending()&&chain.revisions().size()==1&&chain.revisions().get(0).price().equals(new BigDecimal("9.10")),"cadeia de retificações");
  check(ArtespPublicationReader.descendsFrom(thirdUri,uri(ID),chain.supersedes()),"ancestralidade explícita");
  var branch=new ArtespPublicationReader.Result(thirdUri,491,467,a.effective(),old.sha256(),NOW,List.of(thirdRevision));
  var conflict=ArtespPublicationReader.consolidate(List.of(a,b,branch),cat);
  check(conflict.pending()&&conflict.revisions().isEmpty(),"retificações concorrentes");
  var cycleA=new ArtespPublicationReader.Result(a.source(),467,480,a.effective(),a.hash(),NOW,a.revisions());
  var cycle=ArtespPublicationReader.consolidate(List.of(cycleA,b),cat);
  check(cycle.pending()&&cycle.revisions().isEmpty(),"ciclo não autoriza tarifa");
  var revision=TariffRevisionLedger.decode(TariffRevisionLedger.encode(batch.revisions()));
  var resolved=TariffRevisionLedger.attach(cat,revision).tolls().get(0);
  check(resolved.verifiedTariff(1,LocalDate.parse("2026-07-01")).equals(new BigDecimal("8.80")),"vigência aplicada");
  check(resolved.at(LocalDate.parse("2026-07-01")).sourceKind()==NationalTollCatalog.SourceKind.OFFICIAL_STATE,"fonte estadual");
  String annex="<table><tr><th>Concessionária</th><th>Rodovia</th><th>Lote / praça de pedágio</th>"+
   "<th>Localização (km)</th><th>Passeio</th><th>Comercial por eixo</th></tr>"+
   "<tr><td>Renovias</td><td>Rodovia</td><td>SP-340; JAGUARIÚNA</td><td>123+500</td><td>R$ 8,50</td><td>R$ 8,50</td></tr></table>";
  String doc="{\"id\":\""+ID+"\",\"title\":\"DELIBERAÇÃO ARTESP Nº 467\",\"firstLevelSectionName\":\"Atos Normativos\",\"content\":\""+ORIGINAL+annex+"\"}";
  var modern=ArtespPublicationReader.parse(uri(ID),doc.getBytes(StandardCharsets.UTF_8),NOW,cat).orElseThrow();
  check(modern.revisions().size()==1&&modern.revisions().get(0).price().equals(new BigDecimal("8.50")),"anexo de seis colunas");
  check(ArtespPublicationReader.parse(uri(ID),doc.replace("123+500","123+501").getBytes(StandardCharsets.UTF_8),NOW,cat).isEmpty(),"anexo com km divergente");
  System.out.println("Publicações e retificações ARTESP aprovadas");
 }
}
