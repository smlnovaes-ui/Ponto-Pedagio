package br.com.pontopedagio.core;

import java.net.URI;

/** HTTPS services or an explicitly configured device-loopback server (e.g. adb reverse). */
public final class RoutingEndpoint {
 private RoutingEndpoint(){}
 public static boolean transportAllowed(URI uri){
  if(uri==null||uri.getHost()==null||uri.getUserInfo()!=null||uri.getFragment()!=null)return false;
  if("https".equalsIgnoreCase(uri.getScheme()))return true;
  return "http".equalsIgnoreCase(uri.getScheme())&&"127.0.0.1".equals(uri.getHost())&&uri.getPort()>0&&uri.getPort()<=65535;
 }
 public static boolean baseAllowed(URI uri){return transportAllowed(uri)&&uri.getQuery()==null;}
}
