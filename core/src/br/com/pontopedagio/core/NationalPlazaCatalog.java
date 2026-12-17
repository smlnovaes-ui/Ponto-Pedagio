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
 public static final String DATASTORE_URL="https://dados.antt.gov.br/pt_BR/datastore/dump/9aa29243-c54c-4084-bc3d-c44a75c9bd7e?bom=True";
 public static final String DATASTORE_API_URL="https://dados.antt.gov.br/api/3/action/datastore_search?resource_id=9aa29243-c54c-4084-bc3d-c44a75c9bd7e&limit=1000";
 public static final String JSON_URL="https://dados.antt.gov.br/dataset/a7e1e12d-f8e8-40cd-bc1f-57973a4a4a6d/resource/d400debd-8058-4971-9625-8b614b08cf9c/download/dados-dos-praas-de-pedgio.json";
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
   // The ANTT CSV contains unescaped quotes inside unquoted names (Free Flow).
   // A quoted field must still end at a delimiter or line break.
   if(closed)throw new IllegalArgumentException("CSV malformado");cell.append(ch);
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
  if(rows==null)throw new IllegalArgumentException("Estrutura ANTT desconhecida");
  var result=new ArrayList<Plaza>();int rejected=0;final var h=columns;
  for(int i=1;i<rows.size();i++){
   var r=rows.get(i);if(r.stream().allMatch(String::isBlank))continue;
   try{
    if(r.size()!=rows.get(0).size())throw new IllegalArgumentException("Colunas");
    java.util.function.Function<String,String> v=k->r.get(h.get(k)).strip();
    String concession=v.apply("concessionaria"),name=v.apply("praca_de_pedagio"),uf=v.apply("uf").toUpperCase(Locale.ROOT),road=normalizeRoadValue(v.apply("rodovia"),uf),city=v.apply("municipio");
    new Query(road,uf,null,null);if(uf.isBlank()||concession.isBlank()||name.isBlank()||city.isBlank())throw new IllegalArgumentException("Identidade");
    int km=new BigDecimal(v.apply("km_m").replace(',','.')).movePointRight(3).intValueExact();if(km<0)throw new IllegalArgumentException("KM");
    Status status=switch(norm(v.apply("situacao"))){case "ativo","ativa"->Status.ACTIVE;case "inativo","inativa","desativado","desativada"->Status.INACTIVE;default->Status.UNKNOWN;};
    LocalDate end=readDate(v.apply("data_da_inativacao"));
    if(status==Status.ACTIVE&&end!=null)status=Status.UNKNOWN;
    String year=v.apply("ano_do_pnv_snv");Integer ref=year.isEmpty()?null:new BigDecimal(year).intValueExact();
    result.add(new Plaza(concession,name,road,uf,km,city,v.apply("tipo_de_pista"),v.apply("sentido"),status,end,ref,v.apply("latitude"),v.apply("longitude"),retrievedAt));
   }catch(RuntimeException ex){rejected++;}
  }
  return new Catalog(result,rejected,retrievedAt);
 }
 private static String normalizeRoadValue(String raw,String uf){
  try{return normalizeRoad(raw);}catch(IllegalArgumentException first){
   String digits=raw.strip().replaceAll("[^0-9]","");
   if(raw.strip().matches("[0-9]{1,3}")&&!uf.isBlank())return normalizeRoad(uf+"-"+digits);
   throw first;
  }
 }
 static Catalog parseJson(String text,Instant retrievedAt){
  Objects.requireNonNull(retrievedAt);if(text.length()>12_000_000)throw new IllegalArgumentException("Base extensa");
  var rows=jsonRecords(text);if(rows.isEmpty())throw new IllegalArgumentException("Estrutura ANTT JSON desconhecida");
  var csv=new StringBuilder(String.join(";",REQUIRED)).append('\n');
  for(var row:rows){
   for(int i=0;i<REQUIRED.size();i++){
    if(i>0)csv.append(';');String key=REQUIRED.get(i),value=row.getOrDefault(key,"");
    if(key.equals("municipio")&&value.isBlank())value=row.getOrDefault("municipal","");
    csv.append('"').append(value.replace("\"","\"\"")).append('"');
   }
   csv.append('\n');
  }
  return parse(csv.toString(),retrievedAt);
 }
 private static List<Map<String,String>> jsonRecords(String text){
  text=text.replaceFirst("^\\uFEFF","");
  Object root=new RoutingClient.Json(text).read();
  Object value=unwrapJsonRecords(root);
  if(!(value instanceof List<?> records))throw new IllegalArgumentException("Estrutura ANTT JSON desconhecida");
  var out=new ArrayList<Map<String,String>>();
  for(Object record:records){
   if(!(record instanceof Map<?,?> map))continue;
   var row=new LinkedHashMap<String,String>();
   for(var entry:map.entrySet()){
    if(!(entry.getKey() instanceof String key))continue;
    Object raw=entry.getValue();
    row.put(norm(key),raw==null?"":String.valueOf(raw));
   }
   if(row.containsKey("rodovia")&&row.containsKey("praca_de_pedagio"))out.add(row);
  }
  return out;
 }
 private static Object unwrapJsonRecords(Object value){
  if(value instanceof List<?>)return value;
  if(!(value instanceof Map<?,?> map))return null;
  for(String key:List.of("praca-de-pedagio","records")){
   Object direct=map.get(key);if(direct instanceof List<?>)return direct;
  }
  for(String key:List.of("result","data")){
   Object nested=map.get(key);Object records=unwrapJsonRecords(nested);if(records instanceof List<?>)return records;
  }
  // Algumas respostas CKAN alteram o nome do invólucro, mas ainda
  // entregam a lista em algum nível do objeto.
  for(Object nested:map.values()){Object records=unwrapJsonRecords(nested);if(records instanceof List<?>)return records;}
  return null;
 }
 private static Map<String,String> jsonObject(String object){
  var out=new LinkedHashMap<String,String>();int i=object.indexOf('{')+1;
  while(i<object.length()-1){
   while(i<object.length()-1&&(Character.isWhitespace(object.charAt(i))||object.charAt(i)==','))i++;if(i>=object.length()-1)break;
   if(object.charAt(i)!='\"')break;int end=jsonStringEnd(object,i);String key=norm(jsonString(object.substring(i,end+1)));i=end+1;
   while(i<object.length()&&object.charAt(i)!=':')i++;if(i>=object.length())break;i++;while(i<object.length()&&Character.isWhitespace(object.charAt(i)))i++;
   String value;if(i<object.length()&&object.charAt(i)=='\"'){end=jsonStringEnd(object,i);value=jsonString(object.substring(i,end+1));i=end+1;}
   else{int start=i;while(i<object.length()&&object.charAt(i)!=','&&object.charAt(i)!='}')i++;value=object.substring(start,i).strip();if(value.equals("null"))value="";}
   out.put(key,value);
  }
  return out;
 }
 private static int jsonStringEnd(String text,int start){boolean escape=false;for(int i=start+1;i<text.length();i++){char ch=text.charAt(i);if(escape)escape=false;else if(ch=='\\')escape=true;else if(ch=='\"')return i;}throw new IllegalArgumentException("JSON string incompleta");}
 private static String jsonString(String text){
  StringBuilder out=new StringBuilder();for(int i=1;i<text.length()-1;i++){char ch=text.charAt(i);if(ch!='\\'){out.append(ch);continue;}if(++i>=text.length()-1)throw new IllegalArgumentException("JSON escape inválido");ch=text.charAt(i);switch(ch){case 'n'->out.append('\n');case 'r'->out.append('\r');case 't'->out.append('\t');case 'b'->out.append('\b');case 'f'->out.append('\f');case '"','\\','/'->out.append(ch);case 'u'->{if(i+4>=text.length()-1)throw new IllegalArgumentException("JSON unicode inválido");out.append((char)Integer.parseInt(text.substring(i+1,i+5),16));i+=4;}default->throw new IllegalArgumentException("JSON escape inválido");}}return out.toString();
 }
 private static LocalDate readDate(String value){
  if(value.isBlank())return null;
  if(value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}T.*(?:Z|[+-][0-9]{2}:[0-9]{2})"))
   return OffsetDateTime.parse(value).toLocalDate();
  if(value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}(?:[ T]00:00:00(?:\\.0+)?)?"))return LocalDate.parse(value.substring(0,10));
  return LocalDate.parse(value,DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT));
 }
 public static List<Plaza> find(Catalog catalog,Query q){
  return catalog.plazas().stream().filter(p->p.road().equals(q.road())&&(q.uf().isEmpty()||p.uf().equals(q.uf()))&&(q.fromMeters()==null||p.kmMeters()>=q.fromMeters())&&(q.toMeters()==null||p.kmMeters()<=q.toMeters())).sorted(Comparator.comparing(Plaza::uf).thenComparingInt(Plaza::kmMeters).thenComparing(Plaza::concession)).collect(java.util.stream.Collectors.toUnmodifiableList());
 }
 public static Catalog fetch()throws java.io.IOException{
  String raw=fetchText();
  return looksJson(raw)?parseJson(raw,Instant.now()):parse(raw,Instant.now());
 }
 public static Catalog parseOfficialSnapshot(String raw,Instant retrievedAt){
  Objects.requireNonNull(raw);Objects.requireNonNull(retrievedAt);
  return looksJson(raw)?parseJson(raw,retrievedAt):parse(raw,retrievedAt);
 }
 public static String fetchText()throws java.io.IOException{
  // Both URLs are official representations of the same CKAN resource.
  return fetchValidated(NationalPlazaCatalog::download);
 }
 interface Download {String get(String url)throws java.io.IOException;}
 static String fetchValidated(Download transport)throws java.io.IOException{
  var errors=new ArrayList<String>();
  for(String url:List.of(URL,DATASTORE_URL,DATASTORE_API_URL,JSON_URL)){
   String raw="";
   try{
    raw=transport.get(url);var cat=looksJson(raw)?parseJson(raw,Instant.now()):parse(raw,Instant.now());
    if(cat.plazas().isEmpty()||cat.rejected()>cat.plazas().size()/10)throw new IllegalArgumentException("Base incompleta: "+cat.plazas().size()+" válidas; "+cat.rejected()+" rejeitadas");
    return raw;
   }catch(java.io.IOException|RuntimeException e){
    String kind=url.equals(URL)?"CSV":url.equals(DATASTORE_URL)?"Datastore":url.equals(DATASTORE_API_URL)?"Datastore API":"JSON";
    String sample=raw.replaceAll("\\s+"," ");
    if(sample.length()>80)sample=sample.substring(0,80);
    errors.add(kind+": "+e.getClass().getSimpleName()+" "+e.getMessage()+" len="+raw.length()+" prefix="+sample);
   }
  }
  throw new java.io.IOException("ANTT sem representação válida: "+String.join("; ",errors));
 }
 private static boolean looksJson(String raw){
  return raw.replaceFirst("^\\uFEFF","").stripLeading().startsWith("[")||raw.replaceFirst("^\\uFEFF","").stripLeading().startsWith("{");
 }
 private static String download(String url)throws java.io.IOException{
  var c=(javax.net.ssl.HttpsURLConnection)new java.net.URL(url).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestProperty("Accept","text/csv, application/octet-stream");c.setRequestProperty("User-Agent","PontoPedagio/0.0.21");
  try{if(c.getResponseCode()!=200)throw new java.io.IOException("Base ANTT indisponível: HTTP "+c.getResponseCode());
   try(var in=c.getInputStream();var out=new java.io.ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>8_000_000)throw new java.io.IOException("Base extensa");out.write(b,0,n);}byte[] bytes=out.toByteArray();try{return java.nio.charset.StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();}catch(java.nio.charset.CharacterCodingException ex){return new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1);}}
  }finally{c.disconnect();}
 }
}
