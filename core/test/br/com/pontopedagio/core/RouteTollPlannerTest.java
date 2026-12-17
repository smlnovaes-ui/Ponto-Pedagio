package br.com.pontopedagio.core;

import java.net.URI;
import java.util.*;

public class RouteTollPlannerTest {
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){
  URI geo=URI.create("https://maps.example");
  String lorena="[{\"lat\":\"-22.73\",\"lon\":\"-45.12\",\"address\":{\"city\":\"Lorena\",\"country_code\":\"br\",\"ISO3166-2-lvl4\":\"BR-SP\"}}]";
  check(RouteTollPlanner.resolve("Lorena/SP",geo,uri->{check(uri.toString().contains("state=S%C3%A3o+Paulo"));return lorena;}).isPresent());
  check(RouteTollPlanner.resolve("Lorena/RJ",geo,uri->lorena).isEmpty());
  check(RouteTollPlanner.resolve("Lorena/SP",geo,uri->"[]").isEmpty());
  var pending=RouteTollPlanner.search("Lorena/SP","Vitória/ES",geo,URI.create("https://router.example"),uri->"[]");
  check(pending.outbound().status()==RouteWorkflow.Status.ADDRESS_PENDING);
  check(pending.inbound().alternatives().isEmpty());
  System.out.println("Pesquisa de cidades e pendências da simulação aprovadas");
 }
}
