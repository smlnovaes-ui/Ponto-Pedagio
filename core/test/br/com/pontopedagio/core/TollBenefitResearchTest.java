package br.com.pontopedagio.core;

import java.net.URI;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;

public final class TollBenefitResearchTest {
 static final LocalDate DAY=LocalDate.of(2026,12,20);
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static NationalTollCatalog.Toll toll(String name,int km){
  return new NationalTollCatalog.Toll(name,name,"Ecovias Rio Minas","BR-116","RJ","Seropédica",km,
   "-22.716277","-43.716858","ANTT","Crescente e Decrescente","Praça física","Ativa",
   Map.of("categoria_1",new BigDecimal("17.20")),DAY.minusDays(1),null,
   NationalTollCatalog.SourceKind.OFFICIAL_ANTT,"https://www.gov.br/antt/viuva",Instant.now());
 }
 public static void main(String[] args){
  var main=toll("P04 Viúva Graça",211674);var block=toll("P05 Viúva Graça (B)",213103);
  check(TollBenefitResearch.reviewed(main).stream().anyMatch(b->b.kind()==TollBenefitResearch.Kind.NO_DUF),"exceção DUF");
  check(TollBenefitResearch.reviewed(main).stream().noneMatch(b->b.kind()==TollBenefitResearch.Kind.EXEMPTION),"isenção só P05");
  check(TollBenefitResearch.reviewed(block).stream().anyMatch(b->b.kind()==TollBenefitResearch.Kind.EXEMPTION),"isenção P05");
  var op=URI.create("https://www.ecoviasriominas.com.br/servicos/beneficios-tarifarios");
  String html="<h1>Ecovias Rio Minas</h1><p>DBT – Desconto Básico de Tarifa oferece 5% de desconto para todos os veículos com TAG.</p>"+
   "<p>DUF – Desconto de Usuário Frequente progressivo a partir da segunda passagem.</p>";
  var inspected=TollBenefitResearch.inspect(block,op,html,DAY,true);
  check(inspected.stream().anyMatch(b->b.kind()==TollBenefitResearch.Kind.DBT&&b.percent()==5),"DBT extraído");
  check(TollBenefitResearch.inspect(block,URI.create("https://example.com"),html,DAY,false).isEmpty(),"fonte não verificada");
  var result=TollBenefitResearch.discover(block,DAY,null,u->html);
  check(result.benefits().stream().noneMatch(b->b.kind()==TollBenefitResearch.Kind.DUF),"DUF geral não supera exceção");
  check(result.benefits().stream().anyMatch(b->b.kind()==TollBenefitResearch.Kind.NO_DUF),"exceção preservada");
  var other=toll("P06 Outra Praça",300000);
  check(TollBenefitResearch.reviewed(other).isEmpty(),"não espalhar isenção");
  var missing=TollBenefitResearch.discover(other,DAY,q->List.of(),u->{throw new java.io.IOException();});
  check(missing.benefits().isEmpty(),"sem prova não concede benefício");
  System.out.println("Pesquisa de benefícios aprovada");
 }
}
