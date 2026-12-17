package br.com.pontopedagio.core;
import java.net.URI;
public final class LocalRoutingHttpSmoke {
 public static void main(String[] args){
  URI endpoint=URI.create(args[0]);
  for(String destination:new String[]{"Santos/SP","Belo Horizonte/MG","São Paulo/SP","Poços de Caldas/MG","Juiz de Fora/MG","Vitória/ES"}){
   var trip=RouteTollPlanner.search("Lorena/SP",destination,endpoint,endpoint,RoutingClient::https);
   if(trip.outbound().alternatives().isEmpty()||trip.inbound().alternatives().isEmpty())
    throw new AssertionError(destination+" ida="+trip.outbound().message()+" volta="+trip.inbound().message());
   System.out.println("HTTP "+destination+" ida="+trip.outbound().alternatives().get(0).distanceMeters()/1000+
    " km volta="+trip.inbound().alternatives().get(0).distanceMeters()/1000+" km");
  }
 }
}
