package br.com.pontopedagio.core;

import java.net.URI;
import java.time.Instant;

public class SourceDiscoveryTest {
 static int n;
 static void check(boolean value){if(!value)throw new AssertionError("falha "+n);n++;}
 public static void main(String[] args){
  URI directory=URI.create(SourceDiscovery.DIRECTORY);
  String html="<a href=\"ccr-rio-sp\">CCR Rio SP</a><a href=\"ecovias-capixaba\">Ecovias Capixaba</a>";
  var page=new SourceDiscovery.Page(directory,Instant.EPOCH,html);
  var compact=SourceDiscovery.concessions(page,"RioSP");
  check(compact.size()==1);check(compact.get(0).url().toString().endsWith("/ccr-rio-sp"));
  var spaced=SourceDiscovery.concessions(page,"Rio SP");
  check(spaced.size()==1);
  var exact=SourceDiscovery.concessions(page,"Ecovias Capixaba");
  check(exact.size()==1);
  check(SourceDiscovery.concessions(page,"RIO").isEmpty());
  System.out.println(n+" verificações de aliases de fonte aprovadas");
 }
}
