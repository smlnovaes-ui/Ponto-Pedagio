package br.com.pontopedagio.core;
import java.time.*;
import java.util.*;
import static br.com.pontopedagio.core.NationalPlazaCatalog.*;
public class NationalPlazaCatalogTest{
 static int n;static void check(boolean v){if(!v)throw new AssertionError(n);n++;}
 static void reject(Runnable r){try{r.run();throw new AssertionError();}catch(IllegalArgumentException e){n++;}}
 public static void main(String[] args)throws Exception{
  String header="concessionaria;praça_de_pedágio;ano_do_pnv_snv;rodovia;uf;km_m;Município;tipo_de_pista;sentido;situacao;data_da_inativacao;latitude;longitude\n";
  String data="Operadora A;P1;2026;BR-116;RJ;317,500;Cidade A;Principal;Crescente/Decrescente;Ativo;;-22,1;-43,1\nOperadora B;P1;2025;BR-116;RJ;211,674;Cidade B;Principal;Crescente;Inativo;01/03/2026;-22,2;-43,2\nOperadora C;P1;2026;BR-116;SP;86,900;Cidade C;Principal;Decrescente;Ativo;;-22,3;-43,3\nOperadora D;P2;2026;SP-070;SP;25,000;Cidade D;Marginal;Crescente;Ignorado;;;\n";
  var c=parse(header+data,Instant.EPOCH);check(c.plazas().size()==4);check(c.rejected()==0);
  check(find(c,new Query("BR116","",null,null)).size()==3);
  var r=find(c,new Query("BR-116","RJ",200000,300000));check(r.size()==1);check(r.get(0).status()==Status.INACTIVE);check(r.get(0).deactivation().equals(LocalDate.of(2026,3,1)));check(r.get(0).kmMeters()==211674);
  check(find(c,new Query("SP-70","SP",null,null)).get(0).status()==Status.UNKNOWN);
  check(find(c,new Query("BR-101","",null,null)).isEmpty());
  check(find(c,new Query("BR-116","SP",null,null)).get(0).concession().equals("Operadora C"));
  check(parse(header+data.replace("317,500","inválido"),Instant.EPOCH).rejected()==1);
  check(parse(header+data.replace("Ativo;;-22,1","Ativo;02/03/2026;-22,1"),Instant.EPOCH).plazas().get(0).status()==Status.UNKNOWN);
  check(parse(header+data.replace("Operadora A","\"Operadora; A\""),Instant.EPOCH).plazas().get(0).concession().equals("Operadora; A"));
  reject(()->parse("<html>Erro</html>",Instant.EPOCH));reject(()->new Query("BR-116","ZZ",null,null));reject(()->new Query("BR-116","RJ",300,100));
  check(parse(header+data,Instant.EPOCH).plazas().get(0).source().equals(URL));
  var alternate=header.replace("Município","municipal")+data.replace("01/03/2026","2026-03-01 00:00:00");
  check(parse(alternate,Instant.EPOCH).plazas().size()==4);
  var calls=new ArrayList<String>();
  String fallback=fetchValidated(url->{calls.add(url);return url.equals(URL)?"<html>invalid</html>":alternate;});
  check(fallback.equals(alternate));check(calls.equals(List.of(URL,DATASTORE_URL)));
  try{fetchValidated(url->"<html>invalid</html>");throw new AssertionError();}catch(java.io.IOException e){check(e.getMessage().contains("Datastore"));}
  String record="{\"concessionaria\":\"Operadora QA\",\"praca_de_pedagio\":\"P6 QA\",\"ano_do_pnv_snv\":2026,\"rodovia\":\"BR-116\",\"uf\":\"SP\",\"km_m\":86.9,\"municipio\":\"Cidade QA\",\"tipo_de_pista\":\"Principal\",\"sentido\":\"Crescente\",\"situacao\":\"Ativo\",\"data_da_inativacao\":null,\"latitude\":-22.9,\"longitude\":-45.36}";
  String direct="{\"Resultado\":["+record+"]}";
  var jsonCat=parse(directJsonCsv(direct),Instant.EPOCH);check(jsonCat.plazas().size()==1);check(jsonCat.plazas().get(0).kmMeters()==86900);
  check(parse(directJsonCsv("["+record.replace("municipio","municipal")+"]"),Instant.EPOCH).plazas().size()==1);
  check(parse(directJsonCsv("{\"Praças de Pedágio\":["+record+"]}"),Instant.EPOCH).plazas().size()==1);
  reject(()->directJsonCsv("{\"Resultado\":["+record+"],\"Outra lista\":[]}"));
  reject(()->directJsonCsv("<html>erro</html>"));
  reject(()->directJsonCsv("{\"Resultado\":[]}"));
  reject(()->directJsonCsv("["+record.replace("municipio","campo_ausente")+"]"));
  calls.clear();
  check(fetchAll(url->{calls.add(url);return direct;}).equals(directJsonCsv(direct)));
  check(calls.equals(List.of(DIRECT_JSON_URL)));
  calls.clear();
  check(fetchAll(url->{calls.add(url);return url.equals(URL)?alternate:"<html>invalid</html>";}).equals(alternate));
  check(calls.equals(List.of(DIRECT_JSON_URL,URL)));
  try{fetchAll(url->"<html>invalid</html>");throw new AssertionError();}catch(java.io.IOException e){check(e.getMessage().contains("JSON oficial"));check(e.getMessage().contains("CKAN JSON"));}
  System.out.println(n+" verificações de descoberta nacional aprovadas");
 }
}
