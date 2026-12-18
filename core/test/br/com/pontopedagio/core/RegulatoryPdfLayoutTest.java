package br.com.pontopedagio.core;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
public final class RegulatoryPdfLayoutTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static RegulatoryActReader.Result parse(String text){
  var root=URI.create(SourceDiscovery.DIRECTORY+"/ccr-rio-sp/revisoes-e-reajustes/2026");
  var link=new SourceDiscovery.HistoryLink("Decisão",URI.create(root+"/decisao.pdf"),2026,true,root);
  return RegulatoryActReader.parse(link,Instant.parse("2026-12-18T12:00:00Z"),text.getBytes(StandardCharsets.UTF_8),text);
 }
 public static void main(String[] args){
  String intro="Novas tarifas de pedágio a partir das 00:00 do dia 01/01/2027\n";
  var r=parse(intro+"Praça Nº  Categoria 1  Tarifa integral (R$)\nP 06  R$ 17,10\nP 07  18,20\nCategoria 2\nP 08  99,00");
  check(r.rows().size()==2&&r.rows().get(0).cents()==1710&&r.rows().get(1).plazaNumber()==7,"tabela PDF rotulada");
  check(parse(intro+"P 06  17,10").rows().isEmpty(),"sem cabeçalho não extrair");
  check(parse(intro+"Praça Nº  Categoria 1  Tarifa integral (R$)\nP 06  17,10  22,20").rows().isEmpty(),"colunas ambíguas");
  check(parse(intro+"Praça Nº  Categoria 1  Tarifa integral (R$)\nP 06  17,10\nP 06  18,20").status()==RegulatoryActReader.Status.CONFLICT,"duplicidade");
  System.out.println("Leitura conservadora de tabelas PDF aprovada");
 }
}
