package br.com.pontopedagio.core;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.math.BigDecimal;
import java.text.Normalizer;

/** ANTT open-data discovery. Status is a snapshot, not proof of charging on a historical date. */
public final class NationalPlazaCatalog {
 private NationalPlazaCatalog(){}
 public static final String URL="https://dados.antt.gov.br/dataset/a7e1e12d-f8e8-40cd-bc1f-57973a4a4a6d/resource/9aa29243-c54c-4084-bc3d-c44a75c9bd7e/download/dados-dos-praas-de-pedgio.csv";
 public static final String JSON_URL="https://dados.antt.gov.br/api/3/action/datastore_search?resource_id=9aa29243-c54c-4084-bc3d-c44a75c9bd7e&limit=2000";
 public static final String DIRECT_JSON_URL="https://dados.antt.gov.br/dataset/a7e1e12d-f8e8-40cd-bc1f-57973a4a4a6d/resource/d400debd-8058-4971-9625-8b614b08cf9c/download/dados-dos-praas-de-pedgio.json";
 public static final String DATASTORE_URL="https://dados.antt.gov.br/pt_BR/datastore/dump/9aa29243-c54c-4084-bc3d-c44a75c9bd7e?bom=True";
 public enum Status { ACTIVE, INACTIVE, UNKNOWN }
 public record Plaza(String concession,String name,String road,String uf,int kmMeters,String municipality,String lane,String direction,Status status,LocalDate deactivation,Integer referenceYear,String latitude,String longitude,Instant retrievedAt){
  public String source(){return URL;}
 }
 public record Catalog(List<Plaza> plazas,int rejected,Instant retrievedAt){public Catalog{plazas=List.copyOf(plazas);}}
 public record Query(String road,String uf,Integer fromMeters,Integer toMeters){
  public Query{road=normalizeRoad(road);uf=uf==null?"":uf.strip().toUpperCase(Locale.ROOT);if(!uf.isEmpty()&&!Set.of("AC","AL","AP","AM","BA","CE","DF","ES","GO","MA","MT","MS","MG","PA","PB","PR","PE","PI","RJ","RN","RS","RO","RR","SC","SP","SE","TO").contains(uf))throw new IllegalArgumentException("UF inválida");if(fromMeters!=null&&fromMeters<0||toMeters!=null&&toMeters<0||fromMeters!=null&&toMeters!=null&&fromMeters>toMeters)throw new IllegalArgumentException("Trecho inválido");}
 }
 public static String normalizeRoad(String s){
  String v=s.strip().toUpperCase(Locale.ROOT).replaceAll("\\s+","").replace("-","");
  if(!v.matches("[A-Z]{2}[0-9]{1,3}"))throw new IllegalArgumentException("Informe o código da rodovia (ex.: BR-116, SP-070)");
  return v.substring(0,2)+"-"+String.format(Locale.ROOT,"%03d",Integer.parseInt(v.substring(2)));
 }
 static String norm(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","_").replaceAll("^_|_$","");}
 static List<List<String>> csv(String text,char delimiter){
  var rows=new ArrayList<List<String>>();var row=new ArrayList<String>();var cell=new StringBuilder();boolean quote=false,closed=false;
  for(int i=0;i<text.length();i++){
   char ch=text.charAt(i);
   if(quote){if(ch=='"'){if(i+1<text.length()&&text.charAt(i+1)=='"'){cell.append('"');i++;}else{quote=false;closed=true;}}else cell.append(ch);continue;}
   if(ch=='"'&&cell.length()==0&&!closed){quote=true;continue;}
   if(ch==delimiter||ch=='\n'||ch=='\r'){row.add(cell.toString());cell.setLength(0);closed=false;if(ch!=delimiter){if(ch=='\r'&&i+1<text.length()&&text.charAt(i+1)=='\n')i++;rows.add(List.copyOf(row));row.clear();}continue;}
   if(closed||ch=='"')throw new IllegalArgumentException("CSV malformado");cell.append(ch);
  }
  if(quote)throw new IllegalArgumentException("CSV incompleto");if(cell.length()>0||!row.isEmpty()||closed){row.add(cell.toString());rows.add(List.copyOf(row));}return rows;
 }
 static final List<String> REQUIRED=List.of("concessionaria","praca_de_pedagio","ano_do_pnv_snv","rodovia","uf","km_m","municipio","tipo_de_pista","sentido","situacao","data_da_inativacao","latitude","longitude");
 public static Catalog parse(String text,Instant retrievedAt){
  Objects.requireNonNull(retrievedAt);if(text.length()>8_000_000)throw new IllegalArgumentException("Base extensa");
  text=text.replaceFirst("^\\uFEFF","");List<List<String>> rows=null;Map<String,Integer> columns=null;
  for(char delim:new char[]{';',',','\t'})try{
   var candidate=csv(text,delim);if(candidate.isEmpty())continue;var h=new HashMap<String,Integer>();boolean duplicate=false;
   for(int i=0;i<candidate.get(0).size();i++)if(h.put(norm(candidate.get(0).get(i)),i)!=null)duplicate=true;
   if(h.containsKey("municipal")&&!h.containsKey("municipio"))h.put("municipio",h.get("municipal"));
   if(!duplicate&&h.keySet().containsAll(REQUIRED)){rows=candidate;columns=h;break;}
  }catch(IllegalArgumentException ignored){}
  if(rows==null){String first=text.split("\\R",2)[0];String kind=first.stripLeading().startsWith("<")?"HTML":first.stripLeading().startsWith("{")?"JSON":"texto";String header=kind.equals("texto")?first.substring(0,Math.min(first.length(),300)):"";throw new IllegalArgumentException("Estrutura ANTT desconhecida ("+kind+"; "+header+")");}
  var result=new ArrayList<Plaza>();int rejected=0;final var h=columns;
  for(int i=1;i<rows.size();i++){
   var r=rows.get(i);if(r.stream().allMatch(String::isBlank))continue;
   try{
    if(r.size()!=rows.get(0).size())throw new IllegalArgumentException("Colunas");
    java.util.function.Function<String,String> v=k->r.get(h.get(k)).strip();
    String concession=v.apply("concessionaria"),name=v.apply("praca_de_pedagio"),road=normalizeRoad(v.apply("rodovia")),uf=v.apply("uf").toUpperCase(Locale.ROOT),city=v.apply("municipio");
    new Query(road,uf,null,null);if(uf.isBlank()||concession.isBlank()||name.isBlank()||city.isBlank())throw new IllegalArgumentException("Identidade");
    int km=new BigDecimal(v.apply("km_m").replace(',','.')).movePointRight(3).intValueExact();if(km<0)throw new IllegalArgumentException("KM");
    Status status=switch(norm(v.apply("situacao"))){case "ativo","ativa"->Status.ACTIVE;case "inativo","inativa","desativado","desativada"->Status.INACTIVE;default->Status.UNKNOWN;};
    LocalDate end=readDate(v.apply("data_da_inativacao"));
    if(status==Status.ACTIVE&&end!=null)status=Status.UNKNOWN;
    String year=v.apply("ano_do_pnv_snv");Integer ref=year.isEmpty()?null:Integer.valueOf(year);
    result.add(new Plaza(concession,name,road,uf,km,city,v.apply("tipo_de_pista"),v.apply("sentido"),status,end,ref,v.apply("latitude"),v.apply("longitude"),retrievedAt));
   }catch(RuntimeException ex){rejected++;}
  }
  return new Catalog(result,rejected,retrievedAt);
 }
 private static LocalDate readDate(String value){
  if(value.isBlank())return null;
  if(value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}(?:[ T]00:00:00(?:\\.0+)?)?"))return LocalDate.parse(value.substring(0,10));
  return LocalDate.parse(value,DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT));
 }
 public static List<Plaza> find(Catalog catalog,Query q){
  return catalog.plazas().stream().filter(p->p.road().equals(q.road())&&(q.uf().isEmpty()||p.uf().equals(q.uf()))&&(q.fromMeters()==null||p.kmMeters()>=q.fromMeters())&&(q.toMeters()==null||p.kmMeters()<=q.toMeters())).sorted(Comparator.comparing(Plaza::uf).thenComparingInt(Plaza::kmMeters).thenComparing(Plaza::concession)).collect(java.util.stream.Collectors.toUnmodifiableList());
 }
 public static Catalog fetch()throws java.io.IOException{return parse(fetchText(),Instant.now());}
 public static String fetchText()throws java.io.IOException{
  return fetchAll(NationalPlazaCatalog::download);
 }
 static String fetchAll(Download transport)throws java.io.IOException{
  // Prefer the independently published JSON file, not the CKAN API wrapper.
  var errors=new ArrayList<String>();
  try{return directJsonCsv(transport.get(DIRECT_JSON_URL));}catch(java.io.IOException|RuntimeException ex){errors.add("JSON oficial: "+diagnostic(ex));}
  try{return fetchValidated(transport);}catch(java.io.IOException ex){errors.add(ex.getMessage());}
  try{return jsonCsv(transport.get(JSON_URL));}catch(java.io.IOException|RuntimeException ex){errors.add("CKAN JSON: "+diagnostic(ex));}
  throw new java.io.IOException("Nenhuma base ANTT válida: "+String.join("; ",errors));
 }
 private static String diagnostic(Exception ex){return ex.getClass().getSimpleName()+": "+(ex.getMessage()==null?"resposta incompatível com o formato esperado":ex.getMessage());}
 public static Catalog parseOfficialJson(String json,Instant retrievedAt){return parse(directJsonCsv(json),retrievedAt);}
 static String directJsonCsv(String json){
  if(json.length()>8_000_000)throw new IllegalArgumentException("JSON extenso");
  Object root;try{root=new RoutingClient.Json(json.replaceFirst("^\\uFEFF","")).read();}catch(IllegalArgumentException ex){throw new IllegalArgumentException("JSON oficial malformado; caracteres="+json.length(),ex);}
  Object value=root;
  if(root instanceof Map<?,?> m){
   // The independent export may use a dataset-specific label. Require exactly one array and validate every record below.
   var arrays=m.entrySet().stream().filter(e->e.getValue() instanceof List<?>).toList();
   if(arrays.size()!=1)throw new IllegalArgumentException("Envelope JSON ANTT incompatível");
   value=arrays.get(0).getValue();
  }
  if(!(value instanceof List<?> rows)||rows.isEmpty()||rows.size()>20000)throw new IllegalArgumentException("Registros JSON ANTT inválidos");
  var out=new StringBuilder(String.join(";",REQUIRED)).append('\n');
  for(var row:rows){
   if(!(row instanceof Map<?,?> m))throw new IllegalArgumentException("Registro JSON ANTT inválido");
   var values=new HashMap<String,Object>();
   for(var e:m.entrySet()){
    String k=norm(String.valueOf(e.getKey()));if(k.equals("municipal"))k="municipio";
    if(values.containsKey(k))throw new IllegalArgumentException("Campo ambíguo: "+k);
    values.put(k,e.getValue());
   }
   if(!values.keySet().containsAll(REQUIRED))throw new IllegalArgumentException("Campos oficiais ausentes");
   var cells=new ArrayList<String>();for(var k:REQUIRED){Object v=values.get(k);String s;
    if(v==null)s="";else if(v instanceof String st)s=st;else if(v instanceof Number num)s=BigDecimal.valueOf(num.doubleValue()).stripTrailingZeros().toPlainString();else throw new IllegalArgumentException("Tipo JSON ANTT inválido");
    cells.add(quoteCsv(s));
   }
   out.append(String.join(";",cells)).append('\n');
  }
  String csv=out.toString();var cat=parse(csv,Instant.now());
  if(cat.plazas().isEmpty()||cat.rejected()>cat.plazas().size()/10)throw new IllegalArgumentException("JSON oficial incompleto: "+cat.plazas().size()+" válidas; "+cat.rejected()+" rejeitadas");
  return csv;
 }
 static String jsonCsv(String json){
  if(json.length()>8_000_000||!(new RoutingClient.Json(json).read() instanceof Map<?,?> root)||!Boolean.TRUE.equals(root.get("success"))||!(root.get("result") instanceof Map<?,?> result)||!(result.get("records") instanceof List<?> records)||!(result.get("fields") instanceof List<?> fields)||!(result.get("total") instanceof Number total)||records.isEmpty()||total.doubleValue()!=records.size()||records.size()>2000)throw new IllegalArgumentException("JSON CKAN incompleto ou inválido");
  var keys=new ArrayList<String>();var normalized=new HashSet<String>();
  for(var f:fields){if(!(f instanceof Map<?,?> m)||!(m.get("id") instanceof String k)||!normalized.add(norm(k)))throw new IllegalArgumentException("Campos CKAN inválidos");keys.add(k);}
  var out=new StringBuilder();out.append(keys.stream().map(NationalPlazaCatalog::quoteCsv).collect(java.util.stream.Collectors.joining(";"))).append('\n');
  for(var record:records){
   if(!(record instanceof Map<?,?> m)||!m.keySet().containsAll(keys))throw new IllegalArgumentException("Registro CKAN incompleto");
   var row=new ArrayList<String>();
   for(var k:keys){Object v=m.get(k);String text;if(v==null)text="";else if(v instanceof String st)text=st;else if(v instanceof Number num)text=java.math.BigDecimal.valueOf(num.doubleValue()).stripTrailingZeros().toPlainString();else throw new IllegalArgumentException("Tipo CKAN desconhecido");row.add(quoteCsv(text));}
   out.append(String.join(";",row)).append('\n');
  }
  String csv=out.toString();var cat=parse(csv,Instant.now());if(cat.plazas().isEmpty()||cat.rejected()>cat.plazas().size()/10)throw new IllegalArgumentException("JSON CKAN sem estrutura válida");return csv;
 }
 private static String quoteCsv(String s){return "\""+s.replace("\"","\"\"")+"\"";}
 interface Download {String get(String url)throws java.io.IOException;}
 static String fetchValidated(Download transport)throws java.io.IOException{
  var errors=new ArrayList<String>();
  for(String url:List.of(URL,DATASTORE_URL))try{
   String raw=transport.get(url);var cat=parse(raw,Instant.now());
   if(cat.plazas().isEmpty()||cat.rejected()>cat.plazas().size()/10)throw new IllegalArgumentException("Base incompleta: "+cat.plazas().size()+" válidas; "+cat.rejected()+" rejeitadas");
   return raw;
  }catch(java.io.IOException|RuntimeException e){errors.add((url.equals(URL)?"CSV":"Datastore")+": "+e.getClass().getSimpleName()+" "+e.getMessage());}
  throw new java.io.IOException("ANTT sem representação válida: "+String.join("; ",errors));
 }
 private static String download(String url)throws java.io.IOException{
  var c=(javax.net.ssl.HttpsURLConnection)new java.net.URL(url).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestProperty("Accept",(url.equals(JSON_URL)||url.equals(DIRECT_JSON_URL))?"application/json":"text/csv, application/octet-stream");c.setRequestProperty("User-Agent","PontoPedagio/0.0.68 (consulta de dados abertos ANTT)");c.setRequestProperty("Accept-Language","pt-BR,pt;q=0.9");
  try{int status=c.getResponseCode();String type=String.valueOf(c.getContentType()).replaceAll("[\\r\\n]","");if(status!=200)throw new java.io.IOException("Base ANTT indisponível: HTTP "+status+"; Content-Type="+type);
   try(var in=c.getInputStream();var out=new java.io.ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>8_000_000)throw new java.io.IOException("Base extensa");out.write(b,0,n);}byte[] bytes=out.toByteArray();String prefix=new String(bytes,0,Math.min(bytes.length,256),java.nio.charset.StandardCharsets.UTF_8).replace("\uFEFF","").stripLeading();if(prefix.startsWith("<"))throw new java.io.IOException("HTTP "+status+"; Content-Type="+type+"; bytes="+bytes.length+"; corpo HTML/XML, não documento de dados");try{return java.nio.charset.StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();}catch(java.nio.charset.CharacterCodingException ex){return new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1);}}
  }finally{c.disconnect();}
 }
}
