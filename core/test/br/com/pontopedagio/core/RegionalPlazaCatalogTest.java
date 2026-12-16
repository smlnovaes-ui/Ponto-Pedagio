package br.com.pontopedagio.core;

import java.time.Instant;
import java.util.*;

public class RegionalPlazaCatalogTest {
 static int checks;
 static void ok(boolean value){if(!value)throw new AssertionError("check "+checks);checks++;}

 public static void main(String[] args){
  var now=Instant.parse("2026-12-16T00:00:00Z");
  var federal=new NationalPlazaCatalog.Catalog(List.of(),0,now);
  var merged=RegionalPlazaCatalog.merge(federal);
  ok(merged.plazas().size()==31);
  ok(merged.plazas().stream().anyMatch(p->p.name().equals("Caldas")&&p.road().equals("BR-459")));
  ok(merged.plazas().stream().anyMatch(p->p.name().equals("Poços de Caldas")&&p.road().equals("MGC-146")));
  ok(merged.plazas().stream().anyMatch(p->p.name().equals("Jacareí")&&p.source().equals(RegionalPlazaCatalog.RIOSP_LOCATION_SOURCE)));
  ok(merged.plazas().stream().anyMatch(p->p.name().equals("São Lourenço da Serra")&&p.source().equals(RegionalPlazaCatalog.REGIS_LOCATION_SOURCE)));
  ok(merged.plazas().stream().anyMatch(p->p.name().equals("Lapa")&&p.source().equals(RegionalPlazaCatalog.VIA_ARAUCARIA_LOCATION_SOURCE)));
  ok(merged.plazas().stream().anyMatch(p->p.name().equals("Montenegro")&&p.source().equals(RegionalPlazaCatalog.VIASUL_LOCATION_SOURCE)));
  ok(RegionalPlazaCatalog.fallback(now).plazas().size()==31);
  ok(RegionalPlazaCatalog.officialLinks().size()==10);
  ok(RegionalPlazaCatalog.officialLinks().stream().anyMatch(l->l.kind()==SourceDiscovery.Kind.PLAZAS));
  ok(RegionalPlazaCatalog.officialLinks("RioSP").size()==2);
  ok(RegionalPlazaCatalog.officialLinks("ViaSul").stream().allMatch(l->l.url().toString().contains("viasul")));
  var duplicate=new NationalPlazaCatalog.Plaza("federal","Caldas","BR-459","MG",40550,
   "Caldas","dupla","ambos",NationalPlazaCatalog.Status.ACTIVE,null,2026,
   "-21.947222","-46.343889",now);
  ok(RegionalPlazaCatalog.merge(new NationalPlazaCatalog.Catalog(List.of(duplicate),0,now)).plazas().size()==31);
  var federalJacarei=new NationalPlazaCatalog.Plaza("RIOSP","Jacareí","BR-116","SP",165100,
   "Jacareí","dupla","ambos",NationalPlazaCatalog.Status.ACTIVE,null,2026,
   "-23.40","-46.20",now);
  var corrected=RegionalPlazaCatalog.merge(new NationalPlazaCatalog.Catalog(List.of(federalJacarei),0,now));
  var jacarei=corrected.plazas().stream().filter(p->p.name().equals("Jacareí")&&p.road().equals("BR-116")).findFirst().orElseThrow();
  ok(jacarei.source().equals(RegionalPlazaCatalog.RIOSP_LOCATION_SOURCE));
  ok(jacarei.latitude().equals("-23.2967167")&&jacarei.longitude().equals("-46.0079333"));
  ok(RegionalPlazaCatalog.isRegional("RioSP"));
  ok(RegionalPlazaCatalog.isRegional("Autopista Régis Bittencourt"));
  ok(RegionalPlazaCatalog.isRegional("Via Araucária"));
  ok(RegionalPlazaCatalog.isRegional("ViaSul"));
  System.out.println(checks+" verificações do catálogo regional aprovadas");
 }
}
