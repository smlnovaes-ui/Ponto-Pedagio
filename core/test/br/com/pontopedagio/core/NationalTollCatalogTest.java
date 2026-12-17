package br.com.pontopedagio.core;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public class NationalTollCatalogTest {
 static int n; static void check(boolean value){if(!value)throw new AssertionError("falha "+n);n++;}
 public static void main(String[] args){
  String json="{\"total\":3,\"resultados\":["+
   "{\"id\":1,\"grupo_controlador\":\"Grupo A\",\"concessionaria\":\"Via A\",\"rodovia\":\"BR-116\",\"uf\":\"SP\",\"municipio\":\"Lorena\",\"praca\":\"Moreira César\",\"localizacao_raw\":\"km 32,500\",\"categoria_num\":1,\"valor_rs\":\"17,10\",\"orgao_regulador\":\"ANTT\",\"fonte_url\":\"https://fonte/a\"},"+
   "{\"id\":2,\"concessionaria\":\"Via A\",\"rodovia\":\"BR-116\",\"uf\":\"SP\",\"municipio\":\"Lorena\",\"praca\":\"Moreira César\",\"km_m\":\"32.5\",\"categoria_num\":2,\"valor_rs\":\"34,20\",\"fonte_url\":\"https://fonte/a\"},"+
   "{\"id\":3,\"concessionaria\":\"Via B\",\"rodovia\":\"BR-101\",\"uf\":\"RJ\",\"municipio\":\"Niterói\",\"praca\":\"Niterói 1\",\"km\":322.230,\"valor_rs\":\"8,90\",\"categoria_num\":1},"+
   "{\"rodovia\":\"BR-999\",\"uf\":\"SP\",\"praca\":\"Incompleta\"}]}";
  var parsed=NationalTollCatalog.parsePedagioInfo(json,Instant.EPOCH,"https://pedagio.info/api/tarifas");
  check(parsed.rawRows()==4);check(parsed.rejected()==1);check(parsed.catalog().tolls().size()==2);
  var moreira=parsed.catalog().tolls().stream().filter(t->t.name().equals("Moreira César")).findFirst().orElseThrow();
  check(moreira.kmMeters()==32500);check(moreira.road().equals("BR-116"));check(moreira.tariffs().get("categoria_1").equals(new BigDecimal("17.10")));check(moreira.tariffs().get("categoria_2").equals(new BigDecimal("34.20")));
  check(moreira.carTariff().equals(new BigDecimal("17.10")));check(parsed.catalog().withTariff()==2);check(parsed.catalog().coveredUfs().equals(Set.of("SP","RJ")));
  String liveApiShape="{\"total\":1,\"limit\":1,\"offset\":0,\"resultados\":[{\"id\":2587,\"grupo_controlador\":\"Grupo Pátria\",\"concessionaria\":\"CART (Concessionária Auto Raposo Tavares)\",\"rodovia\":\"SP-270/SP-225/SP-327\",\"uf\":\"SP\",\"esfera\":\"estadual\",\"praca\":\"Assis\",\"localizacao_raw\":\"Localização: SP-270, km 453+590\",\"categoria_raw\":\"CAT-9 (moto)\",\"categoria_num\":0,\"valor_rs\":6.65,\"isento\":0,\"situacao_concessao\":\"ativa\",\"fonte_url\":\"https://cartsp.com.br/tarifas\",\"data_referencia\":\"2026-08-28\"}]}";
  var liveApi=NationalTollCatalog.parsePedagioInfo(liveApiShape,Instant.EPOCH,"https://pedagio.info/api/tarifas");
  check(liveApi.catalog().tolls().size()==1);check(liveApi.catalog().withTariff()==1);check(liveApi.catalog().tolls().get(0).tariffs().get("categoria_0").equals(new BigDecimal("6.65")));
  String teraserv="{\"versao\":\"2026-12-16\",\"pracas\":["+
   "{\"praca\":\"P1 - Pedro Canário\",\"uf\":\"ES\",\"rodovia\":\"BR-101\",\"km\":1,\"municipio\":\"Pedro Canário\",\"sentido\":\"Crescente/Decrescente\",\"free_flow\":false,\"concessao\":\"Ecovias Capixaba\",\"regulador\":\"ANTT\",\"tarifa_automovel\":5.2,\"tarifas\":[{\"categoria\":\"1\",\"valor\":5.2},{\"categoria\":\"2\",\"valor\":10.4}],\"tarifa_data\":\"2026-03-02\",\"fonte\":\"https://www.gov.br/antt/\"},"+
   "{\"praca\":\"Free Flow Pelotas\",\"uf\":\"RS\",\"rodovia\":\"BR-116\",\"km\":230.5,\"municipio\":\"Pelotas\",\"free_flow\":true,\"concessao\":\"Ecopistas\",\"regulador\":\"ANTT\",\"tarifa_automovel\":4.5,\"tarifas\":[{\"categoria\":\"Passeio\",\"valor\":4.5}],\"tarifa_data\":\"2026-03-02\",\"fonte\":\"https://www.gov.br/antt/\"}]}";
  var structured=NationalTollCatalog.parseTeraserv(teraserv,Instant.EPOCH,"https://www.teraserv.com.br/ferramentas/pedagios/pracas.json");
  check(structured.rawRows()==2);check(structured.rejected()==0);check(structured.catalog().tolls().size()==2);check(structured.catalog().withTariff()==2);
  var pedro=structured.catalog().tolls().stream().filter(t->t.name().contains("Pedro Canário")).findFirst().orElseThrow();
  check(pedro.carTariff().equals(new BigDecimal("5.20")));check(pedro.tariffs().get("categoria_2").equals(new BigDecimal("10.40")));
  check(structured.catalog().tolls().stream().anyMatch(t->t.type().equals("Free Flow")));
  var teraservSync=NationalCatalogSync.synchronize(List.of(new NationalCatalogSync.Payload("teraserv",NationalTollCatalog.SourceKind.AUXILIARY,"https://www.teraserv.com.br/ferramentas/pedagios/pracas.json",teraserv,NationalCatalogSync.Format.TERASERV)),null,Instant.EPOCH);
  check(teraservSync.accepted());check(teraservSync.catalog().withTariff()==2);
  String encoded=NationalTollCatalog.encode(parsed.catalog());var decoded=NationalTollCatalog.decode(encoded);
  check(decoded.tolls().size()==2);check(decoded.tolls().get(0).tariffs().equals(parsed.catalog().tolls().get(0).tariffs()));
  var old=parsed.catalog();
  String smaller="{\"results\":[{\"rodovia\":\"BR-116\",\"uf\":\"SP\",\"municipio\":\"Lorena\",\"praca\":\"Moreira César\",\"km_m\":\"32.5\",\"categoria_num\":1,\"valor_rs\":\"18,00\"}]}";
  var rejected=NationalCatalogSync.synchronize(List.of(new NationalCatalogSync.Payload("aux",NationalTollCatalog.SourceKind.AUXILIARY,"https://pedagio.info",smaller)),old,Instant.EPOCH);
  check(!rejected.accepted());check(rejected.message().contains("preservada"));
  var accepted=NationalCatalogSync.synchronize(List.of(new NationalCatalogSync.Payload("aux",NationalTollCatalog.SourceKind.AUXILIARY,"https://pedagio.info",json)),null,Instant.EPOCH);
  check(accepted.accepted());check(accepted.diff().added()==2);check(accepted.message().contains("Base aceita"));
  System.out.println(n+" verificações do catálogo tarifário nacional aprovadas");
 }
}
