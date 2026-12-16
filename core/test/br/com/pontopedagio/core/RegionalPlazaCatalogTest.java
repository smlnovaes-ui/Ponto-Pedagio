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
  ok(merged.plazas().size()==8);
  ok(merged.plazas().stream().anyMatch(p->p.name().equals("Caldas")&&p.road().equals("BR-459")));
  ok(merged.plazas().stream().anyMatch(p->p.name().equals("Poços de Caldas")&&p.road().equals("MGC-146")));
  ok(merged.plazas().stream().allMatch(p->p.source().equals(RegionalPlazaCatalog.EPR_LOCATION_SOURCE)));
  ok(RegionalPlazaCatalog.fallback(now).plazas().size()==8);
  ok(RegionalPlazaCatalog.officialLinks().size()==2);
  ok(RegionalPlazaCatalog.officialLinks().stream().anyMatch(l->l.kind()==SourceDiscovery.Kind.PLAZAS));
  var duplicate=new NationalPlazaCatalog.Plaza("federal","Caldas","BR-459","MG",40550,
   "Caldas","dupla","ambos",NationalPlazaCatalog.Status.ACTIVE,null,2026,
   "-21.947222","-46.343889",now);
  ok(RegionalPlazaCatalog.merge(new NationalPlazaCatalog.Catalog(List.of(duplicate),0,now)).plazas().size()==8);
  System.out.println(checks+" verificações do catálogo regional aprovadas");
 }
}
